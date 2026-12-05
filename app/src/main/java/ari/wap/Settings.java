package ari.wap;

import android.content.SharedPreferences;

// shared keys and defaults for the settings screen
final class Settings {
  static final String KEY_LOG_MAX = "log_max_lines";
  static final int DEF_LOG_MAX = 100;
  static final String KEY_LOG_CHARS = "log_max_chars";
  static final int DEF_LOG_CHARS = 300;

  static final String KEY_BRIDGE_RATE = "bridge_rate_seconds";
  static final int DEF_BRIDGE_RATE = 2;
  static final String KEY_CONTACT_LIMIT = "contact_query_limit";
  static final int DEF_CONTACT_LIMIT = 50;
  static final String KEY_READ_LIMIT = "read_message_limit";
  static final int DEF_READ_LIMIT = 20;
  static final String KEY_CACHE_MINUTES = "contact_cache_minutes";
  static final int DEF_CACHE_MINUTES = 5;
  static final String KEY_ALLOW_SHELL = "bridge_allow_shell";
  static final boolean DEF_ALLOW_SHELL = true;
  static final String KEY_QUERY_TIMEOUT = "bridge_query_timeout_seconds";
  static final int DEF_QUERY_TIMEOUT = 5;
  static final String KEY_READY_TTL = "bridge_ready_ttl_seconds";
  static final int DEF_READY_TTL = 30;
  static final String KEY_WARMUP = "bridge_warmup_seconds";
  static final int DEF_WARMUP = 3;
  static final String KEY_AUTO_LAUNCH = "bridge_auto_launch";
  static final boolean DEF_AUTO_LAUNCH = false;

  private Settings () {}

  static int getInt (
    SharedPreferences p, String key, int def, int min, int max
  ) {
    int v = p.getInt (key, def);
    return Math.max (min, Math.min (max, v));
  }

  static boolean getBool (SharedPreferences p, String key, boolean def) {
    return p.getBoolean (key, def);
  }

  static String getString (SharedPreferences p, String key, String def) {
    String v = p.getString (key, def);
    return v == null ? def : v;
  }
}
