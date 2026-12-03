package ari.wap;

import android.content.Context;
import android.content.SharedPreferences;

// shared keys and caller checks for the bridge
final class AutoSend {
  static final String KEY_JIDS = "autosend_jids";
  static final String KEY_MAX_LEN = "autosend_max_len";
  static final String KEY_BROADCAST_ENABLED = "broadcast_enabled";
  static final String KEY_BROADCAST_HANDLERS = "broadcast_handlers";

  static final int DEF_MAX_LEN = 4096;

  // set by the hook from the module's ApplicationInfo; the app falls back to
  // PackageManager when this is not available
  private static volatile int moduleUid = -1;

  private AutoSend () {}

  static void setWapUid (int uid) {
    moduleUid = uid;
  }

  // the caller is WAP, or root/shell when the setting allows it
  static boolean allowsCaller (
    Context ctx, int uid, String pkg, SharedPreferences p
  ) {
    if (p == null)
      return false;
    int wapUid = wapUid (ctx);
    if (wapUid >= 0 && uid == wapUid)
      return true;
    // getSentFromUid is unavailable before API 34; the system still reports
    // the sender package, which cannot be spoofed by the sender
    if (uid < 0 && "ari.wap".equals (pkg))
      return true;
    boolean allowShell =
      Settings.getBool (p, Settings.KEY_ALLOW_SHELL, Settings.DEF_ALLOW_SHELL);
    return allowShell && (uid == 0 || uid == 2000);
  }

  private static int wapUid (Context ctx) {
    int uid = moduleUid;
    if (uid >= 0)
      return uid;
    if (ctx == null)
      return -1;
    try {
      return ctx.getPackageManager ().getPackageUid ("ari.wap", 0);
    } catch (Throwable t) {
      return -1;
    }
  }
}
