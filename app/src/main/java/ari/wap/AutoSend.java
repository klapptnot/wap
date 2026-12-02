package ari.wap;

import android.content.Intent;
import android.content.SharedPreferences;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

// whitelist checks shared by the hook and the auto-send screen
final class AutoSend {
  static final String ACTION_SEND =
    "com.google.android.voicesearch.SEND_MESSAGE_TO_CONTACTS";
  static final String EXTRA_JID =
    "com.google.android.voicesearch.extra.RECIPIENT_CONTACT_CHAT_ID";
  static final String EXTRA_TOKEN = "ari.wap.AUTOSEND_TOKEN";
  static final String EXTRA_BRIDGE = "ari.wap.BRIDGE";

  static final String KEY_ENABLED = "autosend_enabled";
  static final String KEY_JIDS = "autosend_jids";
  static final String KEY_TOKEN = "autosend_token";
  static final String KEY_GROUPS = "autosend_allow_groups";
  static final String KEY_MAX_LEN = "autosend_max_len";
  static final String KEY_BROADCAST_ENABLED = "broadcast_enabled";
  static final String KEY_BROADCAST_HANDLERS = "broadcast_handlers";

  static final int DEF_MAX_LEN = 4096;

  private AutoSend () {}

  // every check must pass; anything missing or unreadable fails closed
  static boolean allows (Intent intent, SharedPreferences p) {
    if (intent == null || p == null)
      return false;
    if (!ACTION_SEND.equals (intent.getAction ()))
      return false;
    if (intent.getClipData () != null || intent.hasExtra (Intent.EXTRA_STREAM))
      return false;

    String jid = intent.getStringExtra (EXTRA_JID);
    String text = intent.getStringExtra (Intent.EXTRA_TEXT);
    String token = intent.getStringExtra (EXTRA_TOKEN);
    String expected = p.getString (KEY_TOKEN, "");
    if (jid == null || text == null || text.isEmpty () || token == null)
      return false;
    if (expected == null || expected.isEmpty ())
      return false;
    if (text.length () > p.getInt (KEY_MAX_LEN, DEF_MAX_LEN))
      return false;
    if (!constantTimeEquals (token, expected))
      return false;
    if (jid.endsWith ("@g.us")) {
      return p.getBoolean (KEY_GROUPS, false) && jids (p).contains (jid);
    }
    return jids (p).contains (jid);
  }

  // bridge sends are resolved by the module app, so only the master token gates
  // them; attachments are allowed here because the module app is trusted
  static boolean allowsBridge (Intent intent, SharedPreferences p) {
    if (intent == null || p == null)
      return false;
    if (!ACTION_SEND.equals (intent.getAction ()))
      return false;

    String jid = intent.getStringExtra (EXTRA_JID);
    String text = intent.getStringExtra (Intent.EXTRA_TEXT);
    String token = intent.getStringExtra (EXTRA_TOKEN);
    String expected = p.getString (KEY_TOKEN, "");
    boolean hasStream =
      intent.getClipData () != null || intent.hasExtra (Intent.EXTRA_STREAM);
    if (jid == null || token == null)
      return false;
    if (expected == null || expected.isEmpty ())
      return false;
    if ((text == null || text.isEmpty ()) && !hasStream)
      return false;
    if (text != null && text.length () > p.getInt (KEY_MAX_LEN, DEF_MAX_LEN))
      return false;
    return constantTimeEquals (token, expected);
  }

  // for logging only, never the message body
  static String jid (Intent intent) {
    if (intent == null)
      return "?";
    String jid = intent.getStringExtra (EXTRA_JID);
    return jid == null ? "?" : jid;
  }

  static boolean constantTimeEquals (String a, String b) {
    if (a == null || b == null)
      return false;
    byte[] x = a.getBytes (StandardCharsets.UTF_8);
    byte[] y = b.getBytes (StandardCharsets.UTF_8);
    int diff = x.length ^ y.length;
    int n = Math.max (x.length, y.length);
    for (int i = 0; i < n; i++) {
      byte xb = i < x.length ? x[i] : 0;
      byte yb = i < y.length ? y[i] : 0;
      diff |= xb ^ yb;
    }
    return diff == 0;
  }

  private static Set<String> jids (SharedPreferences p) {
    Set<String> out = new HashSet<> ();
    String raw = p.getString (KEY_JIDS, "");
    if (raw == null)
      return out;
    for (String part : raw.split ("[,\\n]")) {
      String t = part.trim ();
      if (!t.isEmpty ())
        out.add (t);
    }
    return out;
  }
}
