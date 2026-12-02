package ari.wap;

import android.content.ClipData;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ResultReceiver;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

// module-app side of the token -> contact bridge
final class Bridge {
  static final String AUTHORITY = "ari.wap.bridge";
  static final String ACTION_QUERY_CONTACTS = "ari.wap.QUERY_CONTACTS";
  static final String ACTION_READ_MESSAGES = "ari.wap.READ_MESSAGES";
  static final String ACTION_MEDIA = "ari.wap.MEDIA";
  static final String ACTION_REACT = "ari.wap.REACT";
  static final String ACTION_SEND_MEDIA = "ari.wap.SEND_MEDIA";
  static final String ACTION_SEND_TEXT = "ari.wap.SEND_TEXT";
  static final String ACTION_SESSIONS = "ari.wap.SESSIONS";
  static final String ACTION_READY = "ari.wap.READY";
  static final String ACTION_INCOMING = "ari.wap.INCOMING";
  static final String ACTION_MESSAGE = "ari.wap.MESSAGE";

  static final String EXTRA_TOKEN = "ari.wap.TOKEN";
  static final String EXTRA_NAME = "ari.wap.NAME";
  static final String EXTRA_JID = "ari.wap.JID";
  static final String EXTRA_LIMIT = "ari.wap.LIMIT";
  static final String EXTRA_TYPES = "ari.wap.TYPES";
  static final String EXTRA_ID = "ari.wap.ID";
  static final String EXTRA_EMOJI = "ari.wap.EMOJI";
  static final String EXTRA_ATTACHMENT = "ari.wap.ATTACHMENT";
  static final String EXTRA_MIME = "ari.wap.MIME";
  static final String EXTRA_TEXT = "ari.wap.TEXT";
  static final String EXTRA_REPLY_TO = "ari.wap.REPLY_TO";
  static final String EXTRA_VIEW_ONCE = "ari.wap.VIEW_ONCE";
  static final String EXTRA_HANDLERS = "ari.wap.HANDLERS";
  static final String EXTRA_TTL = "ari.wap.TTL";
  static final String EXTRA_RESULT = "ari.wap.RESULT";
  static final String EXTRA_JSON = "ari.wap.JSON";
  static final String EXTRA_MESSAGES = "ari.wap.MESSAGES";
  static final String EXTRA_MEDIA = "ari.wap.MEDIA_JSON";
  static final String EXTRA_REACT = "ari.wap.REACT_JSON";
  static final String EXTRA_ERROR = "ari.wap.ERROR";

  static final String KEY_TTL = "bridge_ttl_minutes";
  static final String KEY_SESSION = "bridge_session";
  static final String KEY_ALLOWED = "bridge_allowed_packages";
  static final int DEF_TTL = 60;
  static final String KEY_TOKENS = "bridge_tokens";
  static final String PREFS = "bridge";

  // set by BridgeReceiver when the hook announces itself
  static volatile long readyAt;

  private Bridge () {}

  static final class Entry {
    final String jid;
    final String name;
    final boolean group;
    final boolean business;
    final long expiresAt;
    long lastSendAt;

    Entry (
      String jid, String name, boolean group, boolean business, long expiresAt
    ) {
      this.jid = jid;
      this.name = name;
      this.group = group;
      this.business = business;
      this.expiresAt = expiresAt;
    }

    JSONObject toJson () throws JSONException {
      return new JSONObject ()
        .put ("jid", jid)
        .put ("name", name)
        .put ("group", group)
        .put ("business", business)
        .put ("expires", expiresAt)
        .put ("last", lastSendAt);
    }

    static Entry fromJson (JSONObject o) {
      Entry e = new Entry (
        o.optString ("jid"),
        o.optString ("name"),
        o.optBoolean ("group"),
        o.optBoolean ("business"),
        o.optLong ("expires")
      );
      e.lastSendAt = o.optLong ("last");
      return e;
    }
  }

  // asks the hook for contacts and turns each result into a short-lived token
  static Bundle queryContacts (
    Context ctx,
    SharedPreferences remote,
    SharedPreferences local,
    String prefix,
    int limit
  ) {
    Bundle out = new Bundle ();
    String master = master (remote);
    if (master.isEmpty ()) {
      out.putString (EXTRA_ERROR, "no master token");
      return out;
    }
    if (limit <= 0) {
      limit = Settings.getInt (
        remote, Settings.KEY_CONTACT_LIMIT, Settings.DEF_CONTACT_LIMIT, 10, 200
      );
    }
    limit = Math.max (1, Math.min (200, limit));
    ensureReady (ctx, remote);

    Intent intent = new Intent (ACTION_QUERY_CONTACTS)
                      .setPackage ("com.whatsapp")
                      .putExtra (EXTRA_TOKEN, master)
                      .putExtra (EXTRA_NAME, prefix == null ? "" : prefix)
                      .putExtra (EXTRA_LIMIT, limit);
    Bundle data = ask (ctx, intent, timeout (remote));
    if (data == null) {
      out.putString (EXTRA_ERROR, "hook did not answer");
      return out;
    }
    String err = data.getString (EXTRA_ERROR);
    if (err != null) {
      out.putString (EXTRA_ERROR, err);
      return out;
    }
    String json = data.getString (EXTRA_JSON);
    if (json == null) {
      out.putString (EXTRA_ERROR, "empty reply");
      return out;
    }

    try {
      JSONArray contacts = new JSONArray (json);
      Map<String, Entry> map = load (local);
      long ttl = ttlMinutes (remote) * 60_000L;
      long now = System.currentTimeMillis ();
      JSONArray result = new JSONArray ();
      for (int i = 0; i < contacts.length (); i++) {
        JSONObject c = contacts.getJSONObject (i);
        String jid = c.optString ("jid");
        if (jid.isEmpty ())
          continue;
        String token = newToken ();
        Entry e = new Entry (
          jid,
          c.optString ("name"),
          c.optBoolean ("is_group"),
          c.optBoolean ("is_business"),
          now + ttl
        );
        map.put (token, e);
        result.put (new JSONObject ()
            .put ("name", e.name)
            .put ("token", token)
            .put ("is_group", e.group)
            .put ("is_business", e.business)
            .put ("has_chat", c.optBoolean ("has_chat")));
      }
      save (local, map);
      out.putString (EXTRA_JSON, result.toString ());
      return out;
    } catch (JSONException e) {
      out.putString (EXTRA_ERROR, "bad hook reply");
      return out;
    }
  }

  // available WhatsApp accounts, labelled by the caller
  static Bundle sessions (Context ctx, SharedPreferences remote) {
    Bundle out = new Bundle ();
    String master = master (remote);
    if (master.isEmpty ()) {
      out.putString (EXTRA_ERROR, "no master token");
      return out;
    }
    ensureReady (ctx, remote);
    Intent intent = new Intent (ACTION_SESSIONS)
                      .setPackage ("com.whatsapp")
                      .putExtra (EXTRA_TOKEN, master);
    Bundle data = ask (ctx, intent, timeout (remote));
    if (data == null) {
      out.putString (EXTRA_ERROR, "hook did not answer");
      return out;
    }
    String err = data.getString (EXTRA_ERROR);
    if (err != null) {
      out.putString (EXTRA_ERROR, err);
      return out;
    }
    String json = data.getString (EXTRA_JSON);
    if (json == null) {
      out.putString (EXTRA_ERROR, "empty reply");
      return out;
    }
    out.putString (EXTRA_JSON, json);
    return out;
  }

  // rich messages for a token's chat, optionally filtered by type names
  static Bundle read (
    Context ctx,
    SharedPreferences remote,
    SharedPreferences local,
    String token,
    int limit,
    String types
  ) {
    Bundle out = new Bundle ();
    if (token == null || token.isEmpty ()) {
      out.putString (EXTRA_ERROR, "missing token");
      return out;
    }
    String master = master (remote);
    if (master.isEmpty ()) {
      out.putString (EXTRA_ERROR, "no master token");
      return out;
    }
    Map<String, Entry> map = load (local);
    Entry e = map.get (token);
    long now = System.currentTimeMillis ();
    if (e == null || e.expiresAt < now) {
      out.putString (EXTRA_ERROR, "unknown or expired token");
      return out;
    }
    if (limit <= 0)
      limit = 20;
    if (limit > 100)
      limit = 100;

    ensureReady (ctx, remote);
    Intent intent = new Intent (ACTION_READ_MESSAGES)
                      .setPackage ("com.whatsapp")
                      .putExtra (EXTRA_TOKEN, master)
                      .putExtra (EXTRA_JID, e.jid)
                      .putExtra (EXTRA_LIMIT, limit);
    if (types != null && !types.trim ().isEmpty ()) {
      intent.putExtra (EXTRA_TYPES, types.trim ());
    }
    Bundle data = ask (ctx, intent, timeout (remote));
    if (data == null) {
      out.putString (EXTRA_ERROR, "hook did not answer");
      return out;
    }
    String err = data.getString (EXTRA_ERROR);
    if (err != null) {
      out.putString (EXTRA_ERROR, err);
      return out;
    }
    String json = data.getString (EXTRA_MESSAGES);
    if (json == null) {
      out.putString (EXTRA_ERROR, "empty reply");
      return out;
    }
    out.putString (EXTRA_MESSAGES, attachSenderTokens (local, remote, json));
    return out;
  }

  // resolves a message key to its media file for a token's chat
  static Bundle media (
    Context ctx,
    SharedPreferences remote,
    SharedPreferences local,
    String token,
    String id
  ) {
    Bundle out = new Bundle ();
    if (token == null || token.isEmpty ()) {
      out.putString (EXTRA_ERROR, "missing token");
      return out;
    }
    if (id == null || id.isEmpty ()) {
      out.putString (EXTRA_ERROR, "missing id");
      return out;
    }
    String master = master (remote);
    if (master.isEmpty ()) {
      out.putString (EXTRA_ERROR, "no master token");
      return out;
    }
    Entry e = load (local).get (token);
    if (e == null || e.expiresAt < System.currentTimeMillis ()) {
      out.putString (EXTRA_ERROR, "unknown or expired token");
      return out;
    }

    ensureReady (ctx, remote);
    Intent intent = new Intent (ACTION_MEDIA)
                      .setPackage ("com.whatsapp")
                      .putExtra (EXTRA_TOKEN, master)
                      .putExtra (EXTRA_JID, e.jid)
                      .putExtra (EXTRA_ID, id);
    Bundle data = ask (ctx, intent, timeout (remote));
    if (data == null) {
      out.putString (EXTRA_ERROR, "hook did not answer");
      return out;
    }
    String err = data.getString (EXTRA_ERROR);
    if (err != null) {
      out.putString (EXTRA_ERROR, err);
      return out;
    }
    String json = data.getString (EXTRA_MEDIA);
    if (json == null) {
      out.putString (EXTRA_ERROR, "empty reply");
      return out;
    }
    out.putString (EXTRA_MEDIA, json);
    return out;
  }

  // asks the hook to send media through the app's direct sender
  static Bundle sendMedia (
    Context ctx,
    SharedPreferences remote,
    String master,
    String jid,
    String attachment,
    String mime,
    String text,
    String replyTo,
    boolean viewOnce
  ) {
    Bundle out = new Bundle ();
    ensureReady (ctx, remote);
    Intent intent = new Intent (ACTION_SEND_MEDIA)
                      .setPackage ("com.whatsapp")
                      .putExtra (EXTRA_TOKEN, master)
                      .putExtra (EXTRA_JID, jid)
                      .putExtra (EXTRA_ATTACHMENT, attachment)
                      .putExtra (EXTRA_MIME, mime)
                      .putExtra (EXTRA_TEXT, text)
                      .putExtra (EXTRA_REPLY_TO, replyTo)
                      .putExtra (EXTRA_VIEW_ONCE, viewOnce);
    Bundle data = ask (ctx, intent, timeout (remote));
    if (data == null) {
      out.putString (EXTRA_ERROR, "hook did not answer");
      return out;
    }
    String err = data.getString (EXTRA_ERROR);
    if (err != null) {
      out.putString (EXTRA_ERROR, err);
      return out;
    }
    out.putBoolean ("ok", true);
    return out;
  }

  // adds or removes a reaction on one message
  static Bundle react (
    Context ctx,
    SharedPreferences remote,
    SharedPreferences local,
    String token,
    String id,
    String emoji
  ) {
    Bundle out = new Bundle ();
    if (token == null || token.isEmpty ()) {
      out.putString (EXTRA_ERROR, "missing token");
      return out;
    }
    if (id == null || id.isEmpty ()) {
      out.putString (EXTRA_ERROR, "missing id");
      return out;
    }
    if (emoji == null)
      emoji = "";
    String master = master (remote);
    if (master.isEmpty ()) {
      out.putString (EXTRA_ERROR, "no master token");
      return out;
    }
    Entry e = load (local).get (token);
    if (e == null || e.expiresAt < System.currentTimeMillis ()) {
      out.putString (EXTRA_ERROR, "unknown or expired token");
      return out;
    }

    ensureReady (ctx, remote);
    Intent intent = new Intent (ACTION_REACT)
                      .setPackage ("com.whatsapp")
                      .putExtra (EXTRA_TOKEN, master)
                      .putExtra (EXTRA_JID, e.jid)
                      .putExtra (EXTRA_ID, id)
                      .putExtra (EXTRA_EMOJI, emoji);
    Bundle data = ask (ctx, intent, timeout (remote));
    if (data == null) {
      out.putString (EXTRA_ERROR, "hook did not answer");
      return out;
    }
    String err = data.getString (EXTRA_ERROR);
    if (err != null) {
      out.putString (EXTRA_ERROR, err);
      return out;
    }
    String json = data.getString (EXTRA_REACT);
    if (json == null) {
      out.putString (EXTRA_ERROR, "empty reply");
      return out;
    }
    out.putString (EXTRA_REACT, json);
    return out;
  }

  // the hook saw an incoming message; mint a token and fan out to the handlers
  static void incoming (Context ctx, SharedPreferences local, Intent intent) {
    String jid = intent.getStringExtra (EXTRA_JID);
    String name = intent.getStringExtra (EXTRA_NAME);
    String messages = intent.getStringExtra (EXTRA_MESSAGES);
    String handlers = intent.getStringExtra (EXTRA_HANDLERS);
    int ttlMinutes = intent.getIntExtra (EXTRA_TTL, DEF_TTL);
    if (jid == null || jid.isEmpty () || messages == null || handlers == null)
      return;
    if (name == null || name.isEmpty ())
      name = jid;

    Map<String, Entry> map = load (local);
    long now = System.currentTimeMillis ();
    long ttl = (ttlMinutes <= 0 ? DEF_TTL : ttlMinutes) * 60_000L;
    String token = tokenFor (map, jid, name, now, ttl);
    save (local, map);

    JSONObject payload = new JSONObject ();
    try {
      payload.put ("name", name);
      payload.put ("token", token);
      payload.put ("message", new JSONArray (messages));
    } catch (JSONException e) {
      return;
    }
    String json = payload.toString ();
    android.util.Log.i ("WAP", "broadcast: incoming " + jid);

    for (String line : handlers.split ("\n")) {
      String target = line.trim ();
      if (target.isEmpty ())
        continue;
      int slash = target.indexOf ('/');
      if (slash == 0)
        continue; // malformed: no package
      String pkg = slash > 0 ? target.substring (0, slash) : target;
      String cls = slash > 0 ? target.substring (slash + 1) : "";
      if (cls.startsWith ("."))
        cls = pkg + cls;
      if (pkg.isEmpty ())
        continue;
      try {
        Intent i = new Intent (ACTION_MESSAGE);
        if (cls.isEmpty ()) {
          // package-only line: implicit, package-scoped broadcast so
          // runtime-registered receivers (e.g. AutoJS6) can catch it
          i.setPackage (pkg);
        } else {
          i.setComponent (new ComponentName (pkg, cls));
        }
        i.putExtra (EXTRA_JSON, json);
        ctx.sendBroadcast (i);
      } catch (Throwable ignored) {
        // skip a bad handler line
      }
    }
  }

  // turns the hook's {jid, name} sender into {name, token} and stores the token
  private static String attachSenderTokens (
    SharedPreferences local, SharedPreferences remote, String json
  ) {
    try {
      JSONArray arr = new JSONArray (json);
      Map<String, Entry> map = load (local);
      long ttl = ttlMinutes (remote) * 60_000L;
      long now = System.currentTimeMillis ();
      boolean changed = false;
      for (int i = 0; i < arr.length (); i++) {
        JSONObject m = arr.getJSONObject (i);
        JSONObject sender = m.optJSONObject ("sender");
        if (sender == null)
          continue;
        String jid = sender.optString ("jid");
        if (jid.isEmpty ())
          continue;
        String name = sender.optString ("name");
        if (name.isEmpty ())
          name = jid;
        String token = tokenFor (map, jid, name, now, ttl);
        m.put (
          "sender", new JSONObject ().put ("name", name).put ("token", token)
        );
        changed = true;
      }
      if (changed)
        save (local, map);
      return arr.toString ();
    } catch (JSONException e) {
      return json;
    }
  }

  private static String tokenFor (
    Map<String, Entry> map, String jid, String name, long now, long ttl
  ) {
    for (Map.Entry<String, Entry> me : map.entrySet ()) {
      Entry e = me.getValue ();
      if (e.jid.equals (jid) && e.expiresAt >= now)
        return me.getKey ();
    }
    String token = newToken ();
    map.put (
      token, new Entry (jid, name, jid.endsWith ("@g.us"), false, now + ttl)
    );
    return token;
  }

  // resolves a bridge token and fires the same intent Termux:API would
  static Bundle send (
    Context ctx,
    SharedPreferences remote,
    SharedPreferences local,
    String token,
    String text,
    String attachment,
    String mime,
    String jid,
    String name,
    String phone,
    String replyTo,
    boolean viewOnce
  ) {
    Bundle out = new Bundle ();
    boolean hasAttachment = attachment != null && !attachment.isEmpty ();
    if ((text == null || text.isEmpty ()) && !hasAttachment) {
      out.putString (EXTRA_ERROR, "empty text");
      return out;
    }
    int max = remote.getInt (AutoSend.KEY_MAX_LEN, AutoSend.DEF_MAX_LEN);
    if (text != null && text.length () > max) {
      out.putString (EXTRA_ERROR, "text too long");
      return out;
    }
    String master = master (remote);
    if (master.isEmpty ()) {
      out.putString (EXTRA_ERROR, "no master token");
      return out;
    }

    String targetJid;
    String targetName;
    Entry e = null;
    Map<String, Entry> map = null;
    long now = System.currentTimeMillis ();
    if (token != null && !token.isEmpty ()) {
      map = load (local);
      e = map.get (token);
      if (e == null || e.expiresAt < now) {
        out.putString (EXTRA_ERROR, "unknown or expired token");
        return out;
      }
      long rate =
        Settings.getInt (
          remote, Settings.KEY_BRIDGE_RATE, Settings.DEF_BRIDGE_RATE, 0, 60
        )
        * 1000L;
      if (now - e.lastSendAt < rate) {
        out.putString (EXTRA_ERROR, "rate limited");
        return out;
      }
      targetJid = e.jid;
      targetName = name == null || name.isEmpty () ? e.name : name;
    } else if (jid != null && !jid.isEmpty ()) {
      targetJid = jid;
      targetName = name == null || name.isEmpty () ? jid : name;
    } else if (phone != null && !phone.isEmpty ()) {
      String digits = phone.replaceAll ("[^0-9]", "");
      if (digits.isEmpty ()) {
        out.putString (EXTRA_ERROR, "bad phone");
        return out;
      }
      targetJid = digits + "@s.whatsapp.net";
      targetName = name == null || name.isEmpty () ? phone : name;
    } else {
      out.putString (EXTRA_ERROR, "missing token/jid/phone");
      return out;
    }

    String type =
      hasAttachment && mime != null && !mime.isEmpty () ? mime : "text/plain";
    String component;
    String action;
    Intent i;
    StringBuilder cmd = new StringBuilder ();

    if (hasAttachment) {
      // attachments always go through the app's direct sender
      Bundle media = sendMedia (
        ctx,
        remote,
        master,
        targetJid,
        attachment,
        type,
        text,
        replyTo,
        viewOnce
      );
      String err = media.getString (EXTRA_ERROR);
      if (err != null) {
        out.putString (EXTRA_ERROR, err);
        return out;
      }
      if (e != null && map != null) {
        e.lastSendAt = now;
        save (local, map);
      }
      out.putBoolean ("ok", true);
      return out;
    } else if (replyTo != null && !replyTo.isEmpty ()) {
      // ask the hook to open the conversation and send the quoted text
      Bundle textSend =
        sendText (ctx, remote, master, targetJid, text, replyTo);
      String err = textSend.getString (EXTRA_ERROR);
      if (err == null) {
        if (e != null && map != null) {
          e.lastSendAt = now;
          save (local, map);
        }
        out.putBoolean ("ok", true);
        return out;
      }
      out.putString (EXTRA_ERROR, err);
      return out;
    } else {
      component =
        "com.whatsapp.voicemessaging.productinfra.VoiceMessagingActivity";
      action = AutoSend.ACTION_SEND;
      i = new Intent (action);
      i.setComponent (new ComponentName ("com.whatsapp", component));
      i.setPackage ("com.whatsapp");
      i.setType (type);
      i.putExtra (AutoSend.EXTRA_JID, targetJid);
      if (text != null)
        i.putExtra (Intent.EXTRA_TEXT, text);
      i.putExtra (AutoSend.EXTRA_TOKEN, master);
      i.putExtra (
        "com.google.android.voicesearch.extra.RECIPIENT_CONTACT_NAME",
        targetName
      );

      cmd.append ("am start -n com.whatsapp/")
        .append (component)
        .append (" -p com.whatsapp")
        .append (" -a ")
        .append (action)
        .append (" -t ")
        .append (shellQuote (type))
        .append (" -f 0x10000000")
        .append (" --es ")
        .append (AutoSend.EXTRA_JID)
        .append (' ')
        .append (shellQuote (targetJid))
        .append (
          " --es com.google.android.voicesearch.extra.RECIPIENT_CONTACT_NAME "
        )
        .append (shellQuote (targetName))
        .append (" --es ari.wap.AUTOSEND_TOKEN ")
        .append (shellQuote (master));
      if (text != null) {
        cmd.append (" --es android.intent.extra.TEXT ")
          .append (shellQuote (text));
      }
    }
    i.addFlags (Intent.FLAG_ACTIVITY_NEW_TASK);

    if (!amStart (cmd.toString ())) {
      try {
        ctx.startActivity (i);
      } catch (Throwable t) {
        out.putString (EXTRA_ERROR, "could not start WhatsApp");
        return out;
      }
    }
    if (e != null && map != null) {
      e.lastSendAt = now;
      save (local, map);
    }
    out.putBoolean ("ok", true);
    return out;
  }

  // asks the hook to open the conversation and send a quoted text message
  private static Bundle sendText (
    Context ctx,
    SharedPreferences remote,
    String master,
    String jid,
    String text,
    String replyTo
  ) {
    Bundle out = new Bundle ();
    ensureReady (ctx, remote);
    Intent intent = new Intent (ACTION_SEND_TEXT)
                      .setPackage ("com.whatsapp")
                      .putExtra (EXTRA_TOKEN, master)
                      .putExtra (EXTRA_JID, jid)
                      .putExtra (EXTRA_TEXT, text)
                      .putExtra (EXTRA_REPLY_TO, replyTo);
    Bundle data = ask (ctx, intent, timeout (remote));
    if (data == null) {
      out.putString (EXTRA_ERROR, "hook did not answer");
      return out;
    }
    String err = data.getString (EXTRA_ERROR);
    if (err != null) {
      out.putString (EXTRA_ERROR, err);
      return out;
    }
    out.putBoolean ("ok", true);
    return out;
  }

  // sends a broadcast to the hook and waits for its ResultReceiver reply
  private static Bundle ask (Context ctx, Intent intent, long timeoutMs) {
    final Object lock = new Object ();
    final Bundle[] reply = new Bundle[1];
    ResultReceiver receiver =
      new ResultReceiver (new Handler (Looper.getMainLooper ())) {
        @Override
        protected void onReceiveResult (int code, Bundle data) {
          synchronized (lock) {
            reply[0] = data;
            lock.notifyAll ();
          }
        }
      };
    intent.putExtra (EXTRA_RESULT, receiver);
    ctx.sendBroadcast (intent);

    synchronized (lock) {
      long deadline = System.currentTimeMillis () + timeoutMs;
      while (reply[0] == null) {
        long wait = deadline - System.currentTimeMillis ();
        if (wait <= 0)
          break;
        try {
          lock.wait (wait);
        } catch (InterruptedException e) {
          Thread.currentThread ().interrupt ();
          break;
        }
      }
      return reply[0];
    }
  }

  // starts WhatsApp so the hook can register its receiver
  static void ensureReady (Context ctx, SharedPreferences remote) {
    long readyTtl =
      Settings.getInt (
        remote, Settings.KEY_READY_TTL, Settings.DEF_READY_TTL, 5, 120
      )
      * 1000L;
    if (System.currentTimeMillis () - readyAt < readyTtl)
      return;

    String cmd =
      "am start -n "
      + "com.whatsapp/"
      + "com.whatsapp.voicemessaging.productinfra.VoiceMessagingActivity"
      + " -p com.whatsapp"
      + " -a " + AutoSend.ACTION_SEND + " -t text/plain"
      + " -f 0x10000000";
    if (!amStart (cmd)) {
      Intent i = new Intent (AutoSend.ACTION_SEND);
      i.setComponent (new ComponentName (
        "com.whatsapp",
        "com.whatsapp.voicemessaging.productinfra.VoiceMessagingActivity"
      ));
      i.setPackage ("com.whatsapp");
      i.setType ("text/plain");
      i.addFlags (Intent.FLAG_ACTIVITY_NEW_TASK);
      try {
        ctx.startActivity (i);
      } catch (Throwable ignored) {
        // the query is still attempted
      }
    }
    long warmup =
      Settings.getInt (remote, Settings.KEY_WARMUP, Settings.DEF_WARMUP, 1, 15)
      * 1000L;
    long deadline = System.currentTimeMillis () + warmup;
    while (System.currentTimeMillis () < deadline
           && System.currentTimeMillis () - readyAt >= readyTtl) {
      try {
        Thread.sleep (100);
      } catch (InterruptedException e) {
        Thread.currentThread ().interrupt ();
        return;
      }
    }
  }

  // root can start the activity even when the module app is in the background
  private static boolean amStart (String cmd) {
    try {
      Process p = new ProcessBuilder ("su", "-c", cmd)
                    .redirectErrorStream (true)
                    .start ();
      if (p.waitFor (10, TimeUnit.SECONDS)) {
        return p.exitValue () == 0;
      }
      p.destroy ();
    } catch (Throwable ignored) {
      // no root or no su
    }
    return false;
  }

  private static String shellQuote (String s) {
    return "'" + s.replace ("'", "'\\''") + "'";
  }

  private static long timeout (SharedPreferences remote) {
    return Settings.getInt (
             remote,
             Settings.KEY_QUERY_TIMEOUT,
             Settings.DEF_QUERY_TIMEOUT,
             1,
             30
           )
  * 1000L;
  }

  static String master (SharedPreferences remote) {
    String t = remote.getString (AutoSend.KEY_TOKEN, "");
    return t == null ? "" : t;
  }

  static int ttlMinutes (SharedPreferences remote) {
    int v = remote.getInt (KEY_TTL, DEF_TTL);
    return v <= 0 ? DEF_TTL : v;
  }

  static String newToken () {
    byte[] b = new byte[16];
    new SecureRandom ().nextBytes (b);
    StringBuilder sb = new StringBuilder ();
    for (byte x : b) sb.append (String.format ("%02x", x & 0xFF));
    return sb.toString ();
  }

  static Map<String, Entry> load (SharedPreferences local) {
    Map<String, Entry> out = new LinkedHashMap<> ();
    String raw = local.getString (KEY_TOKENS, "");
    if (raw == null || raw.isEmpty ())
      return out;
    try {
      JSONArray arr = new JSONArray (raw);
      long now = System.currentTimeMillis ();
      for (int i = 0; i < arr.length (); i++) {
        JSONObject o = arr.getJSONObject (i);
        String token = o.optString ("token");
        Entry e = Entry.fromJson (o);
        if (token.isEmpty () || e.jid.isEmpty () || e.expiresAt < now)
          continue;
        out.put (token, e);
      }
    } catch (JSONException ignored) {
      // start empty
    }
    return out;
  }

  static void save (SharedPreferences local, Map<String, Entry> map) {
    JSONArray arr = new JSONArray ();
    for (Map.Entry<String, Entry> me : map.entrySet ()) {
      try {
        JSONObject o = me.getValue ().toJson ();
        o.put ("token", me.getKey ());
        arr.put (o);
      } catch (JSONException ignored) {
        // skip this entry
      }
    }
    // commit synchronously: the provider process may be killed right after the
    // call
    local.edit ().putString (KEY_TOKENS, arr.toString ()).commit ();
  }
}
