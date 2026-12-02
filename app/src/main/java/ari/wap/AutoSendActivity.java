package ari.wap;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.Toast;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class AutoSendActivity
  extends Screen implements XposedServiceHelper.OnServiceListener {
  private static final String WHATSAPP = "com.whatsapp";
  private static final String VOICE_ACTIVITY =
    "com.whatsapp.voicemessaging.productinfra.VoiceMessagingActivity";

  private volatile XposedService service;
  private boolean loading;

  private Switch enabled;
  private Switch allowGroups;
  private Switch broadcastEnabled;
  private EditText token;
  private EditText jids;
  private EditText broadcastHandlers;
  private Slider maxLen;
  private Spinner sessionSpinner;
  private final List<String> sessionIds = new ArrayList<> ();

  @Override
  protected void onCreate (Bundle savedInstanceState) {
    super.onCreate (savedInstanceState);
    addHeader ("Auto-send", true, null, null);

    enabled = new Switch (this);
    enabled.setOnCheckedChangeListener ((v, checked) -> {
      if (loading)
        return;
      writeBoolean (AutoSend.KEY_ENABLED, checked);
    });

    allowGroups = new Switch (this);
    allowGroups.setOnCheckedChangeListener ((v, checked) -> {
      if (loading)
        return;
      writeBoolean (AutoSend.KEY_GROUPS, checked);
    });

    switchRow (
      "Enable auto-send", "Bypass verification for whitelisted sends", enabled
    );
    switchRow (
      "Allow groups", "Permit @g.us JIDs in the whitelist", allowGroups
    );

    broadcastEnabled = new Switch (this);
    broadcastEnabled.setOnCheckedChangeListener ((v, checked) -> {
      if (loading)
        return;
      writeBoolean (AutoSend.KEY_BROADCAST_ENABLED, checked);
    });
    switchRow (
      "Broadcast messages",
      "Send incoming messages to the handlers below",
      broadcastEnabled
    );

    broadcastHandlers = new EditText (this);
    broadcastHandlers.setHint ("Handlers, one per line: com.example/.Receiver");
    broadcastHandlers.setMinLines (4);
    broadcastHandlers.setGravity (Gravity.TOP | Gravity.START);
    broadcastHandlers.setInputType (
      InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
      | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    );
    fields.add (broadcastHandlers);
    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams (
      LinearLayout.LayoutParams.MATCH_PARENT,
      LinearLayout.LayoutParams.WRAP_CONTENT
    );
    bp.setMargins (dp (4), dp (8), dp (4), dp (4));
    content.addView (broadcastHandlers, bp);
    bindText (broadcastHandlers, AutoSend.KEY_BROADCAST_HANDLERS);

    token = field ("Token", "");
    bindText (token, AutoSend.KEY_TOKEN);

    jids = new EditText (this);
    jids.setHint ("JIDs, one per line");
    jids.setMinLines (4);
    jids.setGravity (Gravity.TOP | Gravity.START);
    jids.setInputType (
      InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
      | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    );
    fields.add (jids);
    LinearLayout.LayoutParams jp = new LinearLayout.LayoutParams (
      LinearLayout.LayoutParams.MATCH_PARENT,
      LinearLayout.LayoutParams.WRAP_CONTENT
    );
    jp.setMargins (dp (4), dp (8), dp (4), dp (4));
    content.addView (jids, jp);
    bindText (jids, AutoSend.KEY_JIDS);

    maxLen = sliderCard (
      "Max text length",
      "Longer messages are rejected",
      100,
      8192,
      AutoSend.DEF_MAX_LEN,
      " chars",
      v -> writeInt (AutoSend.KEY_MAX_LEN, v)
    );

    sessionSpinner = new Spinner (this);
    card (
      "WhatsApp account", "Choose which account the API uses", sessionSpinner
    );

    Button generate = button ("Generate token", this::generateToken);
    Button test = button ("Test send", this::testSend);
    buttonRow (generate, test);

    section ("Examples");
    commandCard (
      "Request contact tokens",
      "content call --uri content://ari.wap.bridge --method query_contacts"
        + " --extra name:s:Ari"
    );
    commandCard (
      "Send a message",
      "content call --uri content://ari.wap.bridge --method send"
        + " --extra token:s:TOKEN --extra 'text:s:Hello'"
    );
    commandCard (
      "Read the last messages",
      "content call --uri content://ari.wap.bridge --method read"
        + " --extra token:s:TOKEN --extra limit:i:20"
    );
    commandCard (
      "Read only some message types",
      "content call --uri content://ari.wap.bridge --method read"
        + " --extra token:s:TOKEN --extra limit:i:20"
        + " --extra types:s:text,image,reaction"
    );
    commandCard (
      "Fetch a message's media",
      "content call --uri content://ari.wap.bridge --method media"
        + " --extra token:s:TOKEN --extra id:s:MESSAGE_ID"
    );
    commandCard (
      "Send with an attachment",
      "content call --uri content://ari.wap.bridge --method send"
        + " --extra token:s:TOKEN --extra 'text:s:Caption'"
        + " --extra attachment:s:content://... --extra mime:s:image/jpeg"
    );
    commandCard (
      "Send a view-once image",
      "content call --uri content://ari.wap.bridge --method send"
        + " --extra token:s:TOKEN --extra attachment:s:content://..."
        + " --extra mime:s:image/jpeg --extra view_once:b:true"
    );
    commandCard (
      "Reply to a message",
      "content call --uri content://ari.wap.bridge --method send"
        + " --extra token:s:TOKEN --extra 'text:s:Reply'"
        + " --extra reply_to:s:MESSAGE_ID"
    );
    commandCard (
      "Reply with an attachment",
      "content call --uri content://ari.wap.bridge --method send"
        + " --extra token:s:TOKEN --extra 'text:s:Caption'"
        + " --extra attachment:s:content://... --extra mime:s:image/jpeg"
        + " --extra reply_to:s:MESSAGE_ID"
    );
    commandCard (
      "React to a message",
      "content call --uri content://ari.wap.bridge --method react"
        + " --extra token:s:TOKEN --extra id:s:MESSAGE_ID --extra emoji:s:👍"
    );
    commandCard (
      "List WhatsApp accounts",
      "content call --uri content://ari.wap.bridge --method sessions"
    );
    commandCard (
      "Select an account",
      "content call --uri content://ari.wap.bridge --method set_session"
        + " --extra session:s:1003"
    );
    commandCard (
      "Use WhatsApp's own activity",
      "am start -n "
        + "com.whatsapp/"
        + "com.whatsapp.voicemessaging.productinfra.VoiceMessagingActivity"
        + " -p com.whatsapp"
        + " -a com.google.android.voicesearch.SEND_MESSAGE_TO_CONTACTS"
        + " -t text/plain"
        + " -f 0x10000000"
        + " --es "
        + "com.google.android.voicesearch.extra.RECIPIENT_CONTACT_CHAT_ID "
        + "'JID'"
        + " --es com.google.android.voicesearch.extra.RECIPIENT_CONTACT_NAME "
        + "'Ari'"
        + " --es android.intent.extra.TEXT 'Hello'"
        + " --es ari.wap.AUTOSEND_TOKEN 'YOUR_MASTER_TOKEN'"
    );

    section ("Filters for contact query");
    card (
      "name",
      "Prefix to match contact or group names. Example: --extra name:s:Ari",
      null
    );
    card ("limit", "Maximum results. Example: --extra limit:i:20", null);

    section ("Options for send");
    card ("token", "Bridge token returned by query_contacts", null);
    card (
      "text",
      "Message text, or the caption for an attachment. Example: --extra "
        + "'text:s:Hello'",
      null
    );
    card (
      "attachment",
      "Content URI for an attachment. Example: --extra "
        + "attachment:s:content://...",
      null
    );
    card (
      "mime", "Attachment MIME type. Example: --extra mime:s:image/jpeg", null
    );
    card (
      "reply_to",
      "Message id from read; sends as a reply. Example: --extra "
        + "reply_to:s:MESSAGE_ID",
      null
    );
    card (
      "view_once",
      "true to send an image as view-once. Example: --extra view_once:b:true",
      null
    );

    section ("Options for react");
    card ("token", "Bridge token returned by query_contacts", null);
    card ("id", "Message id from read", null);
    card (
      "emoji",
      "Reaction emoji; empty removes the reaction. Example: --extra emoji:s:👍",
      null
    );

    section ("Options for read");
    card ("token", "Bridge token returned by query_contacts", null);
    card (
      "limit", "Number of messages to return. Example: --extra limit:i:20", null
    );
    card (
      "types",
      "Comma-separated, case-insensitive type names: text, image, video,"
        + " voice_note, audio, document, sticker, location, contact, poll, "
        + "reaction,"
        + " deleted, system, call, unknown. Empty returns all; unknown names "
        + "are"
        + " ignored. image includes view-once (42); video includes captions and"
        + " view-once (3/13/43); voice_note and audio share 2/82 and split by"
        + " PTT-/mime; reaction comes from message_add_on 56; unknown includes"
        + " 12/99/116 and add-ons 67/74/79. Example: --extra "
        + "types:s:text,image",
      null
    );

    section ("Message shape");
    card (
      "id", "Opaque message key; use it for reply_to and the media method", null
    );
    card ("timestamp", "Epoch milliseconds", null);
    card ("from_me", "true when this account sent the message", null);
    card (
      "sender",
      "Groups only: {name, token}; the token can be used with send",
      null
    );
    card ("type", "One of the type names above", null);
    card ("text", "Body, or the caption for image/video/document", null);
    card (
      "media",
      "{id, mime, size, duration_s, width, height, filename, view_once};"
        + " pass media.id to the media method",
      null
    );
    card ("location", "{lat, lon, name}", null);
    card ("reaction", "{emoji, target_id}", null);
    card ("reply_to", "{id, from_me, type, text}", null);
    card ("forwarded", "true when the message was forwarded", null);
    card ("edited", "true when the message was edited", null);

    section ("Options for media");
    card ("token", "Bridge token returned by query_contacts", null);
    card ("id", "media.id or message id from read", null);
    card (
      "reply",
      "{path, mime, size, filename, data?}; data is base64 for files up to 256 "
        + "KiB",
      null
    );

    section ("Options for sessions");
    card (
      "session", "Account id from sessions; empty selects the most recent", null
    );

    section ("Broadcasts");
    card (
      "Broadcast messages",
      "Forward incoming messages to the handlers below",
      null
    );
    card (
      "handlers",
      "One per line: package/.Receiver (exported), or just package for a "
        + "runtime receiver (e.g. AutoJS6)",
      null
    );
    card (
      "payload",
      "ari.wap.MESSAGE with ari.wap.JSON = {name, token, message: [...]}",
      null
    );
    card ("token", "The token can be passed to send to reply", null);

    section ("Options for send with an attachment");
    card ("attachment", "Content URI for the media", null);
    card ("mime", "Media MIME type, e.g. image/jpeg", null);
    card ("reply_to", "Message id to quote", null);
    card ("view_once", "true sends an image as view-once", null);
    card (
      "direct send",
      "Attachments always send directly; images arrive as images"
        + " and other media as documents, with the caption carried",
      null
    );

    section ("Options for the direct activity");
    card (
      "-n",
      "com.whatsapp/"
        + "com.whatsapp.voicemessaging.productinfra.VoiceMessagingActivity",
      null
    );
    card (
      "-p",
      "com.whatsapp (must match the component; not the Google app package)",
      null
    );
    card (
      "-a", "com.google.android.voicesearch.SEND_MESSAGE_TO_CONTACTS", null
    );
    card ("-t", "text/plain", null);
    card ("RECIPIENT_CONTACT_CHAT_ID", "Target JID", null);
    card ("RECIPIENT_CONTACT_NAME", "Display name for the contact", null);
    card ("android.intent.extra.TEXT", "Message text", null);
    card (
      "ari.wap.AUTOSEND_TOKEN",
      "Must match the token on this screen; the literal MASTER is denied",
      null
    );

    section ("Security");
    card ("token", "Short-lived bridge token; it resolves to a JID", null);
    card (
      "callers",
      "Only com.termux.api, com.termux, root, and adb shell are accepted",
      null
    );

    finishLayout (true);

    XposedService s = MainActivity.shared;
    if (s != null)
      load (s);
    XposedServiceHelper.registerListener (this);
  }

  private void bindText (EditText e, String key) {
    e.addTextChangedListener (new TextWatcher () {
      @Override
      public void beforeTextChanged (
        CharSequence s, int start, int count, int after
      ) {}

      @Override
      public void onTextChanged (
        CharSequence s, int start, int before, int count
      ) {}

      @Override
      public void afterTextChanged (Editable s) {
        if (loading)
          return;
        XposedService x = service;
        if (x == null)
          return;
        x.getRemotePreferences (GROUP)
          .edit ()
          .putString (key, s.toString ())
          .apply ();
      }
    });
  }

  private void writeBoolean (String key, boolean value) {
    XposedService x = service;
    if (x == null)
      return;
    x.getRemotePreferences (GROUP).edit ().putBoolean (key, value).apply ();
  }

  private void writeInt (String key, int value) {
    XposedService x = service;
    if (x == null)
      return;
    x.getRemotePreferences (GROUP).edit ().putInt (key, value).apply ();
  }

  private void writeString (String key, String value) {
    XposedService x = service;
    if (x == null)
      return;
    x.getRemotePreferences (GROUP).edit ().putString (key, value).apply ();
  }

  private void loadSessions (XposedService s) {
    SharedPreferences remote = s.getRemotePreferences (GROUP);
    new Thread (() -> {
      Bundle res = Bridge.sessions (getApplicationContext (), remote);
      String json = res.getString (Bridge.EXTRA_JSON);
      if (json == null)
        return;
      try {
        JSONArray arr = new JSONArray (json);
        List<String> ids = new ArrayList<> ();
        List<String> labels = new ArrayList<> ();
        for (int i = 0; i < arr.length (); i++) {
          JSONObject o = arr.getJSONObject (i);
          String id = o.optString ("session_id");
          String name = o.optString ("profile_name");
          if (id.isEmpty ())
            continue;
          ids.add (id);
          labels.add (name + " (" + id + ")");
        }
        runOnUiThread (() -> {
          sessionIds.clear ();
          sessionIds.addAll (ids);
          ArrayAdapter<String> adapter = new ArrayAdapter<> (
            this, android.R.layout.simple_spinner_item, labels
          );
          adapter.setDropDownViewResource (
            android.R.layout.simple_spinner_dropdown_item
          );
          sessionSpinner.setAdapter (adapter);
          String selected = remote.getString (Bridge.KEY_SESSION, "");
          int index = sessionIds.indexOf (selected);
          if (index >= 0)
            sessionSpinner.setSelection (index);
          sessionSpinner.setOnItemSelectedListener (
            new AdapterView.OnItemSelectedListener () {
              @Override
              public void onItemSelected (
                AdapterView<?> parent, View view, int position, long id
              ) {
                if (position >= 0 && position < sessionIds.size ()) {
                  writeString (Bridge.KEY_SESSION, sessionIds.get (position));
                }
              }

              @Override
              public void onNothingSelected (AdapterView<?> parent) {}
            }
          );
        });
      } catch (JSONException ignored) {
        // leave the spinner empty
      }
    }, "wap-sessions").start ();
  }

  private void load (XposedService s) {
    service = s;
    SharedPreferences p = s.getRemotePreferences (GROUP);
    runOnUiThread (() -> {
      loading = true;
      enabled.setChecked (p.getBoolean (AutoSend.KEY_ENABLED, false));
      allowGroups.setChecked (p.getBoolean (AutoSend.KEY_GROUPS, false));
      broadcastEnabled.setChecked (
        p.getBoolean (AutoSend.KEY_BROADCAST_ENABLED, false)
      );
      token.setText (p.getString (AutoSend.KEY_TOKEN, ""));
      jids.setText (p.getString (AutoSend.KEY_JIDS, ""));
      broadcastHandlers.setText (
        p.getString (AutoSend.KEY_BROADCAST_HANDLERS, "")
      );
      maxLen.set (Settings.getInt (
        p, AutoSend.KEY_MAX_LEN, AutoSend.DEF_MAX_LEN, 100, 8192
      ));
      loading = false;
    });
    loadSessions (s);
  }

  @Override
  public void onServiceBind (XposedService s) {
    load (s);
  }

  @Override
  public void onServiceDied (XposedService s) {
    service = null;
  }

  private void generateToken () {
    byte[] bytes = new byte[24];
    new SecureRandom ().nextBytes (bytes);
    StringBuilder sb = new StringBuilder ();
    for (byte b : bytes) sb.append (String.format ("%02x", b & 0xFF));
    token.setText (sb.toString ());
  }

  // fires the same intent Termux:API would, so the hook path can be checked
  // from here
  private void testSend () {
    String jid = firstJid ();
    if (jid == null) {
      toast ("Add a JID first");
      return;
    }
    Intent i = new Intent (AutoSend.ACTION_SEND);
    i.setComponent (new ComponentName (WHATSAPP, VOICE_ACTIVITY));
    i.setPackage (WHATSAPP);
    i.setType ("text/plain");
    i.putExtra (AutoSend.EXTRA_JID, jid);
    i.putExtra (Intent.EXTRA_TEXT, "WAP auto-send test");
    i.putExtra (AutoSend.EXTRA_TOKEN, token.getText ().toString ().trim ());
    i.addFlags (Intent.FLAG_ACTIVITY_NEW_TASK);
    try {
      startActivity (i);
    } catch (ActivityNotFoundException e) {
      toast ("WhatsApp not installed");
    }
  }

  private String firstJid () {
    for (String part : jids.getText ().toString ().split ("[,\\n]")) {
      String t = part.trim ();
      if (!t.isEmpty ())
        return t;
    }
    return null;
  }

  private void toast (String text) {
    Toast.makeText (this, text, Toast.LENGTH_SHORT).show ();
  }
}
