package ari.wap;

import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ResultReceiver;
import android.util.Log;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONObject;

public class Hook extends XposedModule {
  private static final String TAG = "WAP";

  private static final String DEF_CLASS = "X.0qQ";
  private static final String DEF_PCLASS = "X.18H";
  private static final String DEF_METHOD = "Bpu";

  // broadcasts wait here until the app has a Context to send from
  private final List<Intent> pending = new ArrayList<> ();
  // WhatsApp's classloader, used to reach the app's own send/reaction APIs
  private ClassLoader appClassLoader;

  @Override
  public void onPackageLoaded (XposedModuleInterface.PackageLoadedParam param) {
    if (!param.isFirstPackage ())
      return;
    appClassLoader = param.getDefaultClassLoader ();

    SharedPreferences prefs = getRemotePreferences ("config");
    if (!prefs.getBoolean ("enabled", true)) {
      report ("hook: disabled in config", 0);
      return;
    }

    ClassLoader classLoader = param.getDefaultClassLoader ();
    hookFeatures (classLoader, prefs);
    hookAutoSend (classLoader);
    hookMessageInserts (classLoader);
    registerBridgeReceiver ();
  }

  private void hookFeatures (ClassLoader classLoader, SharedPreferences prefs) {
    String clsName = prefs.getString ("class", DEF_CLASS);
    String pclsName = prefs.getString ("pclass", DEF_PCLASS);
    String methodName = prefs.getString ("method", DEF_METHOD);

    Set<String> enabled = Features.parseNames (
      prefs.getString (Features.KEY_ENABLED, Features.DEF_ENABLED)
    );
    Set<String> known =
      Features.parseDiscovered (prefs.getString (Features.KEY_DISCOVERED, ""))
        .keySet ();
    boolean byDefault = prefs.getBoolean (Features.KEY_DEFAULT, false);

    try {
      Class<?> c = Class.forName (clsName, false, classLoader);
      Class<?> pc = Class.forName (pclsName, false, classLoader);
      Method target = null;

      // the call site owner can be a subclass of the declaring class
      for (Class<?> k = c; k != null && target == null;
        k = k.getSuperclass ()) {
        for (Method m : k.getDeclaredMethods ()) {
          if (!m.getName ().equals (methodName))
            continue;
          if (m.getReturnType () != boolean.class)
            continue;
          Class<?>[] p = m.getParameterTypes ();
          if (p.length == 1 && p[0] == pc) {
            target = m;
            break;
          }
        }
      }

      if (target == null) {
        report ("hook: method not found in " + clsName, 2);
        return;
      }

      // each member is logged once, the method is called a lot
      Set<String> seen = Collections.synchronizedSet (new HashSet<> ());
      AtomicBoolean announced = new AtomicBoolean (false);

      hook (target).intercept (chain -> {
        // the enum is initialized by now, so listing it is safe
        if (announced.compareAndSet (false, true))
          announce (pc);

        Object arg = chain.getArg (0);
        String name =
          arg instanceof Enum ? ((Enum<?>) arg).name () : String.valueOf (arg);
        boolean force =
          enabled.contains (name) || (byDefault && !known.contains (name));
        if (seen.add (name)) {
          report (
            "feature " + name + (force ? ": forced on" : ": passed through"),
            force ? 1 : 0
          );
        }
        return force ? Boolean.TRUE : chain.proceed ();
      });
      report (
        "hook: hooked " + clsName + "." + methodName + ", " + enabled.size ()
          + " enabled",
        1
      );
    } catch (Throwable t) {
      Log.e (TAG, "hook failed", t);
      report (
        "hook: failed, " + t.getClass ().getSimpleName () + ": "
          + t.getMessage (),
        2
      );
    }
  }

  // forces the Assistant verification flag only for whitelisted text sends
  private void hookAutoSend (ClassLoader classLoader) {
    try {
      Class<?> svc = Class.forName (
        "com.whatsapp.voicemessaging.productinfra.VoiceMessagingService",
        false,
        classLoader
      );
      Method perform = null;
      for (Method m : svc.getDeclaredMethods ()) {
        if (!m.getName ().equals ("performAction"))
          continue;
        Class<?>[] p = m.getParameterTypes ();
        if (p.length == 3 && p[0] == Intent.class && p[1] == boolean.class
            && p[2] == Bundle.class) {
          perform = m;
          break;
        }
      }
      if (perform == null) {
        report ("autosend: performAction not found", 2);
        return;
      }

      hook (perform).intercept (chain -> {
        Intent intent = (Intent) chain.getArg (0);
        boolean verified = (Boolean) chain.getArg (1);
        Bundle bundle = (Bundle) chain.getArg (2);
        if (intent != null) {
          Bundle extras = intent.getExtras ();
          report (
            "autosend: performAction " + intent.getAction ()
              + " extras=" + (extras == null ? "none" : extras.keySet ()),
            0
          );
        }
        if (!verified) {
          // read on each call so UI changes apply without a WhatsApp restart
          SharedPreferences p = getRemotePreferences ("config");
          if (AutoSend.allowsBridge (intent, p)) {
            report (
              "autosend: bridge verified for " + AutoSend.jid (intent), 1
            );
            return chain.proceed (new Object[] {intent, true, bundle});
          }
          if (AutoSend.allows (intent, p)) {
            report (
              "autosend: forced verified for " + AutoSend.jid (intent), 1
            );
            return chain.proceed (new Object[] {intent, true, bundle});
          }
          if (intent != null
              && AutoSend.ACTION_SEND.equals (intent.getAction ())) {
            report ("autosend: denied " + AutoSend.jid (intent), 0);
          }
        }
        return chain.proceed ();
      });
      report (
        "autosend: hooked " + perform.getDeclaringClass ().getName () + "."
          + perform.getName (),
        1
      );
    } catch (Throwable t) {
      report ("autosend: hook failed, " + t.getClass ().getSimpleName (), 2);
    }
  }

  // every message insert goes through requery's SQLiteDatabase; hook it and
  // fan out incoming messages to the configured broadcast handlers
  private void hookMessageInserts (ClassLoader cl) {
    try {
      Class<?> db =
        Class.forName ("android.database.sqlite.SQLiteDatabase", false, cl);
      int hooked = 0;
      for (Method m : db.getDeclaredMethods ()) {
        String name = m.getName ();
        Class<?>[] p = m.getParameterTypes ();
        if (name.equals ("insertOrThrow") && p.length == 3
            && p[0] == String.class && p[1] == String.class
            && p[2] == ContentValues.class) {
          hookInsert (m);
          hooked++;
        } else if (name.equals ("insertWithOnConflict") && p.length == 4
                   && p[0] == String.class && p[1] == String.class
                   && p[2] == ContentValues.class && p[3] == int.class) {
          hookInsert (m);
          hooked++;
        }
      }
      report (
        "broadcast: hooked " + hooked + " message insert methods",
        hooked > 0 ? 1 : 2
      );
    } catch (Throwable t) {
      report ("broadcast: hook failed, " + t.getClass ().getSimpleName (), 2);
    }
  }

  private void hookInsert (Method m) {
    hook (m).intercept (chain -> {
      Object table = chain.getArg (0);
      Object values = chain.getArg (2);
      Object result = chain.proceed ();
      if ("message".equals (table) && values instanceof ContentValues) {
        ContentValues cv = (ContentValues) values;
        Integer fromMe = cv.getAsInteger ("from_me");
        if (fromMe != null && fromMe == 0) {
          String keyId = cv.getAsString ("key_id");
          Integer chatRow = cv.getAsInteger ("chat_row_id");
          if (keyId != null && chatRow != null) {
            scheduleBroadcast (chatRow, keyId);
          }
        }
      }
      return result;
    });
  }

  private void scheduleBroadcast (int chatRowId, String keyId) {
    SharedPreferences p = getRemotePreferences ("config");
    if (!p.getBoolean (AutoSend.KEY_BROADCAST_ENABLED, false))
      return;
    String handlers = p.getString (AutoSend.KEY_BROADCAST_HANDLERS, "");
    if (handlers == null || handlers.trim ().isEmpty ())
      return;
    String session = p.getString (Bridge.KEY_SESSION, "");
    int ttl = Settings.getInt (p, Bridge.KEY_TTL, Bridge.DEF_TTL, 1, 1440);
    new Handler (Looper.getMainLooper ()).postDelayed (() -> new Thread (() -> {
      try {
        String jid = WaDb.chatJidByRowId (chatRowId, session);
        if (jid == null)
          return;
        String name = WaDb.contactNameForJid (jid, session);
        String message = WaDb.readMessageByKey (jid, keyId, session);
        if (message == null)
          return;
        JSONArray arr = new JSONArray ();
        arr.put (new JSONObject (message));
        Intent i = new Intent (Bridge.ACTION_INCOMING)
                     .setPackage (Features.MODULE_PKG)
                     .putExtra (Bridge.EXTRA_JID, jid)
                     .putExtra (Bridge.EXTRA_NAME, name)
                     .putExtra (Bridge.EXTRA_MESSAGES, arr.toString ())
                     .putExtra (Bridge.EXTRA_HANDLERS, handlers)
                     .putExtra (Bridge.EXTRA_TTL, ttl);
        send (i);
        report ("broadcast: incoming " + jid, 1);
      } catch (Throwable t) {
        report ("broadcast: failed, " + t.getClass ().getSimpleName (), 2);
      }
    }, "wap-broadcast").start (), 500);
  }

  // the hook's dynamic receiver only lives while WhatsApp's process is alive
  private void registerBridgeReceiver () {
    Context ctx = appContext ();
    if (ctx == null) {
      new Handler (Looper.getMainLooper ())
        .postDelayed (this::registerBridgeReceiver, 500);
      return;
    }
    IntentFilter filter = new IntentFilter (Bridge.ACTION_QUERY_CONTACTS);
    filter.addAction (Bridge.ACTION_READ_MESSAGES);
    filter.addAction (Bridge.ACTION_MEDIA);
    filter.addAction (Bridge.ACTION_REACT);
    filter.addAction (Bridge.ACTION_SEND_MEDIA);
    filter.addAction (Bridge.ACTION_SEND_TEXT);
    filter.addAction (Bridge.ACTION_SESSIONS);
    BroadcastReceiver receiver = new BroadcastReceiver () {
      @Override
      public void onReceive (Context context, Intent intent) {
        if (Bridge.ACTION_READ_MESSAGES.equals (intent.getAction ())) {
          handleBridgeRead (intent);
        } else if (Bridge.ACTION_MEDIA.equals (intent.getAction ())) {
          handleBridgeMedia (intent);
        } else if (Bridge.ACTION_REACT.equals (intent.getAction ())) {
          handleBridgeReact (intent);
        } else if (Bridge.ACTION_SEND_MEDIA.equals (intent.getAction ())) {
          handleBridgeSendMedia (intent);
        } else if (Bridge.ACTION_SEND_TEXT.equals (intent.getAction ())) {
          handleBridgeSendText (intent);
        } else if (Bridge.ACTION_SESSIONS.equals (intent.getAction ())) {
          handleBridgeSessions (intent);
        } else {
          handleBridgeQuery (intent);
        }
      }
    };
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ctx.registerReceiver (receiver, filter, Context.RECEIVER_EXPORTED);
    } else {
      ctx.registerReceiver (receiver, filter);
    }
    send (new Intent (Bridge.ACTION_READY).setPackage (Features.MODULE_PKG));
  }

  private void handleBridgeQuery (Intent intent) {
    SharedPreferences p = getRemotePreferences ("config");
    String expected = p.getString (AutoSend.KEY_TOKEN, "");
    String token = intent.getStringExtra (Bridge.EXTRA_TOKEN);
    if (expected == null || expected.isEmpty ()
        || !AutoSend.constantTimeEquals (token, expected)) {
      report ("bridge: query denied", 0);
      return;
    }
    ResultReceiver result = resultReceiver (intent);
    if (result == null)
      return;
    String prefix = intent.getStringExtra (Bridge.EXTRA_NAME);
    int requested = intent.getIntExtra (
      Bridge.EXTRA_LIMIT,
      Settings.getInt (
        p, Settings.KEY_CONTACT_LIMIT, Settings.DEF_CONTACT_LIMIT, 10, 200
      )
    );
    final int limit = Math.max (1, Math.min (200, requested));
    int cache = Settings.getInt (
      p, Settings.KEY_CACHE_MINUTES, Settings.DEF_CACHE_MINUTES, 0, 60
    );
    final String session = p.getString (Bridge.KEY_SESSION, "");
    new Thread (() -> {
      Bundle out = new Bundle ();
      try {
        String json = WaDb.query (prefix, limit, cache, session);
        out.putString (Bridge.EXTRA_JSON, json);
        result.send (0, out);
        report ("bridge: query ok", 1);
      } catch (Throwable t) {
        out.putString (
          Bridge.EXTRA_ERROR,
          t.getClass ().getSimpleName () + ": " + t.getMessage ()
        );
        result.send (1, out);
        report ("bridge: query failed, " + t.getClass ().getSimpleName (), 2);
      }
    }, "wap-contacts").start ();
  }

  private void handleBridgeRead (Intent intent) {
    SharedPreferences p = getRemotePreferences ("config");
    String expected = p.getString (AutoSend.KEY_TOKEN, "");
    String token = intent.getStringExtra (Bridge.EXTRA_TOKEN);
    if (expected == null || expected.isEmpty ()
        || !AutoSend.constantTimeEquals (token, expected)) {
      report ("bridge: read denied", 0);
      return;
    }
    ResultReceiver result = resultReceiver (intent);
    if (result == null)
      return;
    String jid = intent.getStringExtra (Bridge.EXTRA_JID);
    int requested = intent.getIntExtra (
      Bridge.EXTRA_LIMIT,
      Settings.getInt (
        p, Settings.KEY_READ_LIMIT, Settings.DEF_READ_LIMIT, 5, 100
      )
    );
    final int limit = Math.max (1, Math.min (100, requested));
    final String session = p.getString (Bridge.KEY_SESSION, "");
    final String types = intent.getStringExtra (Bridge.EXTRA_TYPES);
    if (jid == null || jid.isEmpty ()) {
      Bundle out = new Bundle ();
      out.putString (Bridge.EXTRA_ERROR, "missing jid");
      result.send (1, out);
      return;
    }
    new Thread (() -> {
      Bundle out = new Bundle ();
      try {
        String json = WaDb.readMessages (jid, limit, session, types);
        out.putString (Bridge.EXTRA_MESSAGES, json);
        result.send (0, out);
        report ("bridge: read ok", 1);
      } catch (Throwable t) {
        out.putString (
          Bridge.EXTRA_ERROR,
          t.getClass ().getSimpleName () + ": " + t.getMessage ()
        );
        result.send (1, out);
        report ("bridge: read failed, " + t.getClass ().getSimpleName (), 2);
      }
    }, "wap-read").start ();
  }

  private void handleBridgeMedia (Intent intent) {
    SharedPreferences p = getRemotePreferences ("config");
    String expected = p.getString (AutoSend.KEY_TOKEN, "");
    String token = intent.getStringExtra (Bridge.EXTRA_TOKEN);
    if (expected == null || expected.isEmpty ()
        || !AutoSend.constantTimeEquals (token, expected)) {
      report ("bridge: media denied", 0);
      return;
    }
    ResultReceiver result = resultReceiver (intent);
    if (result == null)
      return;
    String jid = intent.getStringExtra (Bridge.EXTRA_JID);
    String id = intent.getStringExtra (Bridge.EXTRA_ID);
    final String session = p.getString (Bridge.KEY_SESSION, "");
    if (jid == null || jid.isEmpty () || id == null || id.isEmpty ()) {
      Bundle out = new Bundle ();
      out.putString (Bridge.EXTRA_ERROR, "missing jid or id");
      result.send (1, out);
      return;
    }
    new Thread (() -> {
      Bundle out = new Bundle ();
      try {
        String json = WaDb.mediaPath (jid, id, session);
        out.putString (Bridge.EXTRA_MEDIA, json);
        result.send (0, out);
        report ("bridge: media ok", 1);
      } catch (Throwable t) {
        out.putString (
          Bridge.EXTRA_ERROR,
          t.getClass ().getSimpleName () + ": " + t.getMessage ()
        );
        result.send (1, out);
        report ("bridge: media failed, " + t.getClass ().getSimpleName (), 2);
      }
    }, "wap-media").start ();
  }

  private void handleBridgeReact (Intent intent) {
    SharedPreferences p = getRemotePreferences ("config");
    String expected = p.getString (AutoSend.KEY_TOKEN, "");
    String token = intent.getStringExtra (Bridge.EXTRA_TOKEN);
    if (expected == null || expected.isEmpty ()
        || !AutoSend.constantTimeEquals (token, expected)) {
      report ("bridge: react denied", 0);
      return;
    }
    ResultReceiver result = resultReceiver (intent);
    if (result == null)
      return;
    String jid = intent.getStringExtra (Bridge.EXTRA_JID);
    String id = intent.getStringExtra (Bridge.EXTRA_ID);
    String emoji = intent.getStringExtra (Bridge.EXTRA_EMOJI);
    final String session = p.getString (Bridge.KEY_SESSION, "");
    if (jid == null || jid.isEmpty () || id == null || id.isEmpty ()
        || emoji == null || emoji.isEmpty ()) {
      Bundle out = new Bundle ();
      out.putString (Bridge.EXTRA_ERROR, "missing jid, id or emoji");
      result.send (1, out);
      return;
    }
    new Thread (() -> {
      Bundle out = new Bundle ();
      try {
        String json = WaDb.react (jid, id, emoji, session, appClassLoader);
        out.putString (Bridge.EXTRA_REACT, json);
        result.send (0, out);
        report ("bridge: react ok", 1);
      } catch (Throwable t) {
        out.putString (
          Bridge.EXTRA_ERROR,
          t.getClass ().getSimpleName () + ": " + t.getMessage ()
        );
        result.send (1, out);
        report ("bridge: react failed, " + t.getClass ().getSimpleName (), 2);
      }
    }, "wap-react").start ();
  }

  private void handleBridgeSendMedia (Intent intent) {
    SharedPreferences p = getRemotePreferences ("config");
    String expected = p.getString (AutoSend.KEY_TOKEN, "");
    String token = intent.getStringExtra (Bridge.EXTRA_TOKEN);
    if (expected == null || expected.isEmpty ()
        || !AutoSend.constantTimeEquals (token, expected)) {
      report ("bridge: send media denied", 0);
      return;
    }
    ResultReceiver result = resultReceiver (intent);
    if (result == null)
      return;
    String jid = intent.getStringExtra (Bridge.EXTRA_JID);
    String attachment = intent.getStringExtra (Bridge.EXTRA_ATTACHMENT);
    String mime = intent.getStringExtra (Bridge.EXTRA_MIME);
    String text = intent.getStringExtra (Bridge.EXTRA_TEXT);
    String replyTo = intent.getStringExtra (Bridge.EXTRA_REPLY_TO);
    boolean viewOnce = intent.getBooleanExtra (Bridge.EXTRA_VIEW_ONCE, false);
    final String session = p.getString (Bridge.KEY_SESSION, "");
    Bundle out = new Bundle ();
    if (jid == null || jid.isEmpty () || attachment == null
        || attachment.isEmpty ()) {
      out.putString (Bridge.EXTRA_ERROR, "missing jid or attachment");
      result.send (1, out);
      return;
    }
    // attachments always go through the app's direct sender
    new Thread (() -> {
      Bundle reply = new Bundle ();
      try {
        String json = WaDb.sendMediaDirect (
          jid,
          attachment,
          mime,
          text,
          replyTo,
          viewOnce,
          session,
          appClassLoader
        );
        reply.putString (Bridge.EXTRA_JSON, json);
        result.send (0, reply);
        report ("bridge: send media direct ok", 1);
      } catch (Throwable t) {
        Throwable cause = t;
        if (t instanceof java.lang.reflect.InvocationTargetException
            && t.getCause () != null) {
          cause = t.getCause ();
        }
        reply.putString (
          Bridge.EXTRA_ERROR,
          cause.getClass ().getSimpleName () + ": " + cause.getMessage ()
        );
        result.send (1, reply);
        report (
          "bridge: send media direct failed, "
            + cause.getClass ().getSimpleName (),
          2
        );
      }
    }, "wap-send-media").start ();
  }

  // opens the conversation with the quote pre-filled, then auto-sends the text
  private void handleBridgeSendText (Intent intent) {
    SharedPreferences p = getRemotePreferences ("config");
    String expected = p.getString (AutoSend.KEY_TOKEN, "");
    String token = intent.getStringExtra (Bridge.EXTRA_TOKEN);
    if (expected == null || expected.isEmpty ()
        || !AutoSend.constantTimeEquals (token, expected)) {
      report ("bridge: send text denied", 0);
      return;
    }
    ResultReceiver result = resultReceiver (intent);
    if (result == null)
      return;
    String jid = intent.getStringExtra (Bridge.EXTRA_JID);
    String text = intent.getStringExtra (Bridge.EXTRA_TEXT);
    String replyTo = intent.getStringExtra (Bridge.EXTRA_REPLY_TO);
    Bundle out = new Bundle ();
    if (jid == null || jid.isEmpty () || text == null || text.isEmpty ()
        || replyTo == null || replyTo.isEmpty ()) {
      out.putString (Bridge.EXTRA_ERROR, "missing jid, text or reply_to");
      result.send (1, out);
      return;
    }
    final String session = p.getString (Bridge.KEY_SESSION, "");
    new Thread (() -> {
      Bundle reply = new Bundle ();
      try {
        String json =
          WaDb.sendTextDirect (jid, text, replyTo, session, appClassLoader);
        reply.putString (Bridge.EXTRA_JSON, json);
        result.send (0, reply);
        report ("bridge: send text ok", 1);
      } catch (Throwable t) {
        Throwable cause = t;
        if (t instanceof java.lang.reflect.InvocationTargetException
            && t.getCause () != null) {
          cause = t.getCause ();
        }
        reply.putString (
          Bridge.EXTRA_ERROR,
          cause.getClass ().getSimpleName () + ": " + cause.getMessage ()
        );
        result.send (1, reply);
        report (
          "bridge: send text failed, " + cause.getClass ().getSimpleName (), 2
        );
      }
    }, "wap-send-text").start ();
  }

  private void handleBridgeSessions (Intent intent) {
    SharedPreferences p = getRemotePreferences ("config");
    String expected = p.getString (AutoSend.KEY_TOKEN, "");
    String token = intent.getStringExtra (Bridge.EXTRA_TOKEN);
    if (expected == null || expected.isEmpty ()
        || !AutoSend.constantTimeEquals (token, expected)) {
      report ("bridge: sessions denied", 0);
      return;
    }
    ResultReceiver result = resultReceiver (intent);
    if (result == null)
      return;
    new Thread (() -> {
      Bundle out = new Bundle ();
      try {
        String json = WaDb.sessions ();
        out.putString (Bridge.EXTRA_JSON, json);
        result.send (0, out);
        report ("bridge: sessions ok", 1);
      } catch (Throwable t) {
        out.putString (
          Bridge.EXTRA_ERROR,
          t.getClass ().getSimpleName () + ": " + t.getMessage ()
        );
        result.send (1, out);
        report (
          "bridge: sessions failed, " + t.getClass ().getSimpleName (), 2
        );
      }
    }, "wap-sessions").start ();
  }

  private static ResultReceiver resultReceiver (Intent intent) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      return intent
        .getParcelableExtra (Bridge.EXTRA_RESULT, ResultReceiver.class);
    }
    return intent.getParcelableExtra (Bridge.EXTRA_RESULT);
  }

  // sends every enum member as NAME:index:persists
  private void announce (Class<?> e) {
    try {
      Object[] consts = e.getEnumConstants ();
      if (consts == null)
        return;
      Field flag = persistsField (e);

      List<Features.Entry> out = new ArrayList<> ();
      for (Object o : consts) {
        Enum<?> en = (Enum<?>) o;
        boolean persists = false;
        if (flag != null) {
          try {
            persists = flag.getBoolean (o);
          } catch (Throwable ignored) {
            // leave false
          }
        }
        out.add (new Features.Entry (en.name (), en.ordinal (), persists));
      }
      send (new Intent (Features.ACTION_FEATURES)
          .putExtra ("features", Features.encodeDiscovered (out)));
    } catch (Throwable t) {
      report (
        "hook: listing features failed, " + t.getClass ().getSimpleName (), 2
      );
    }
  }

  // the one boolean instance field of the enum, by name first
  private static Field persistsField (Class<?> e) {
    Field only = null;
    int count = 0;
    for (Field f : e.getDeclaredFields ()) {
      if (Modifier.isStatic (f.getModifiers ())
          || f.getType () != boolean.class)
        continue;
      if (f.getName ().equals ("retainedUntilAppRestart")) {
        f.setAccessible (true);
        return f;
      }
      only = f;
      count++;
    }
    if (only == null || count != 1)
      return null;
    only.setAccessible (true);
    return only;
  }

  private static Context appContext () {
    try {
      Object app = Class.forName ("android.app.ActivityThread")
                     .getMethod ("currentApplication")
                     .invoke (null);
      return app instanceof Context ? (Context) app : null;
    } catch (Throwable t) {
      return null;
    }
  }

  // logcat always, module app log box when it can be reached
  private void report (String text, int kind) {
    Log.i (TAG, text);
    send (new Intent (Features.ACTION_LOG)
        .putExtra ("msg", text)
        .putExtra ("kind", kind));
  }

  private synchronized void send (Intent intent) {
    pending.add (intent.setPackage (Features.MODULE_PKG));

    Context ctx = appContext ();
    if (ctx == null)
      return;
    for (Intent i : pending) {
      try {
        ctx.sendBroadcast (i);
      } catch (Throwable t) {
        Log.w (TAG, "broadcast failed", t);
      }
    }
    pending.clear ();
  }
}
