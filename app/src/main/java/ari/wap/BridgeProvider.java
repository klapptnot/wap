package ari.wap;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

// client API: content://ari.wap.bridge, call("query_contacts") / call("send")
public class BridgeProvider
  extends ContentProvider implements XposedServiceHelper.OnServiceListener {
  private static final String GROUP = "config";
  private static final long BIND_TIMEOUT_MS = 5_000;

  private volatile XposedService service;
  private final CountDownLatch bound = new CountDownLatch (1);

  @Override
  public boolean onCreate () {
    XposedServiceHelper.registerListener (this);
    return true;
  }

  @Override
  public Bundle call (String method, String arg, Bundle extras) {
    Bundle out = new Bundle ();
    XposedService s = awaitService ();
    if (s == null) {
      out.putString (Bridge.EXTRA_ERROR, "module inactive");
      return out;
    }
    Context ctx = getContext ();
    if (ctx == null) {
      out.putString (Bridge.EXTRA_ERROR, "no context");
      return out;
    }
    SharedPreferences remote = s.getRemotePreferences (GROUP);
    if (!allowedCaller (remote)) {
      out.putString (Bridge.EXTRA_ERROR, "caller not allowed");
      return out;
    }
    SharedPreferences local =
      ctx.getSharedPreferences (Bridge.PREFS, Context.MODE_PRIVATE);

    if ("sessions".equals (method)) {
      return Bridge.sessions (ctx, remote);
    }
    if ("set_session".equals (method)) {
      String session = extras == null ? "" : extras.getString ("session", "");
      remote.edit ()
        .putString (Bridge.KEY_SESSION, session == null ? "" : session)
        .apply ();
      out.putBoolean ("ok", true);
      return out;
    }
    if ("query_contacts".equals (method)) {
      String name = extras == null ? "" : extras.getString ("name", "");
      int limit = intExtra (extras, "limit", -1);
      String session = extras == null ? null : extras.getString ("session");
      return Bridge.queryContacts (ctx, remote, local, name, limit, session);
    }
    if ("read".equals (method)) {
      String token = extras == null ? null : extras.getString ("token");
      String types = extras == null ? null : extras.getString ("types");
      int limit = intExtra (extras, "limit", -1);
      if (limit <= 0) {
        limit = Settings.getInt (
          remote, Settings.KEY_READ_LIMIT, Settings.DEF_READ_LIMIT, 5, 100
        );
      }
      String session = extras == null ? null : extras.getString ("session");
      return Bridge.read (ctx, remote, local, token, limit, types, session);
    }
    if ("media".equals (method)) {
      String token = extras == null ? null : extras.getString ("token");
      String id = extras == null ? null : extras.getString ("id");
      return Bridge.media (ctx, remote, local, token, id, callerPackage ());
    }
    if ("react".equals (method)) {
      String token = extras == null ? null : extras.getString ("token");
      String id = extras == null ? null : extras.getString ("id");
      String emoji = extras == null ? null : extras.getString ("emoji");
      String session = extras == null ? null : extras.getString ("session");
      return Bridge.react (ctx, remote, local, token, id, emoji, session);
    }
    if ("send".equals (method)) {
      String token = extras == null ? null : extras.getString ("token");
      String text = extras == null ? null : extras.getString ("text");
      String attachment =
        extras == null ? null : decode (extras.getString ("attachment"));
      String mime = extras == null ? null : extras.getString ("mime");
      String jid = extras == null ? null : extras.getString ("jid");
      String phone = extras == null ? null : extras.getString ("phone");
      String replyTo = extras == null ? null : extras.getString ("reply_to");
      boolean viewOnce = extras != null && boolExtra (extras, "view_once");
      String session = extras == null ? null : extras.getString ("session");
      return Bridge.send (
        ctx,
        remote,
        local,
        token,
        text,
        attachment,
        mime,
        jid,
        phone,
        replyTo,
        viewOnce,
        session
      );
    }
    out.putString (Bridge.EXTRA_ERROR, "unknown method");
    return out;
  }

  // `content call` URL-encodes values that contain ':' (e.g. content:// URIs)
  private static String decode (String value) {
    if (value == null || value.indexOf ('%') < 0)
      return value;
    try {
      return java.net.URLDecoder.decode (value, "UTF-8");
    } catch (Throwable ignored) {
      return value;
    }
  }

  // MCP tools pass booleans as strings, so accept either form
  private static boolean boolExtra (Bundle extras, String key) {
    return boolExtra (extras, key, false);
  }

  private static boolean boolExtra (Bundle extras, String key, boolean def) {
    if (extras == null)
      return def;
    String s = extras.getString (key);
    if (s != null)
      return Boolean.parseBoolean (s.trim ());
    return extras.getBoolean (key, def);
  }

  // MCP tools pass numbers as strings, so accept either form
  private static int intExtra (Bundle extras, String key, int def) {
    if (extras == null)
      return def;
    String s = extras.getString (key);
    if (s != null) {
      try {
        return Integer.parseInt (s.trim ());
      } catch (NumberFormatException ignored) {
        return def;
      }
    }
    return extras.getInt (key, def);
  }

  // package of the app that called the bridge, so the hook can grant it read
  // access to the media provider URI
  private String callerPackage () {
    Context ctx = getContext ();
    if (ctx == null)
      return null;
    String[] pkgs =
      ctx.getPackageManager ().getPackagesForUid (Binder.getCallingUid ());
    return pkgs != null && pkgs.length > 0 ? pkgs[0] : null;
  }

  private boolean allowedCaller (SharedPreferences remote) {
    int uid = Binder.getCallingUid ();
    if (uid == Process.myUid ())
      return true;
    boolean allowShell = Settings.getBool (
      remote, Settings.KEY_ALLOW_SHELL, Settings.DEF_ALLOW_SHELL
    );
    if (allowShell && (uid == 0 || uid == 2000))
      return true;
    Context ctx = getContext ();
    if (ctx == null)
      return false;
    String[] pkgs = ctx.getPackageManager ().getPackagesForUid (uid);
    if (pkgs == null)
      return false;
    Set<String> allowed =
      Features.parseNames (remote.getString (Bridge.KEY_ALLOWED, ""));
    for (String p : pkgs) {
      if (allowed.contains (p))
        return true;
    }
    return false;
  }

  private XposedService awaitService () {
    XposedService s = service;
    if (s == null)
      s = MainActivity.shared;
    if (s != null)
      return s;
    try {
      bound.await (BIND_TIMEOUT_MS, TimeUnit.MILLISECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread ().interrupt ();
    }
    s = service;
    if (s == null)
      s = MainActivity.shared;
    return s;
  }

  @Override
  public void onServiceBind (XposedService s) {
    service = s;
    MainActivity.shared = s;
    bound.countDown ();
  }

  @Override
  public void onServiceDied (XposedService s) {
    service = null;
    if (MainActivity.shared == s)
      MainActivity.shared = null;
  }

  @Override
  public String getType (Uri uri) {
    return null;
  }

  @Override
  public Cursor query (
    Uri uri,
    String[] projection,
    String selection,
    String[] selectionArgs,
    String sortOrder
  ) {
    return null;
  }

  @Override
  public Uri insert (Uri uri, ContentValues values) {
    return null;
  }

  @Override
  public int delete (Uri uri, String selection, String[] selectionArgs) {
    return 0;
  }

  @Override
  public int update (
    Uri uri, ContentValues values, String selection, String[] selectionArgs
  ) {
    return 0;
  }
}
