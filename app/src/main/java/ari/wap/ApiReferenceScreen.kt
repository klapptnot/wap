package ari.wap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ApiReferenceScreen() {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        start = Dimens.ScreenPadding,
        top = Dimens.ScreenPadding,
        end = Dimens.ScreenPadding,
        bottom = Dimens.ScreenBottomInset,
      ),
    verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
  ) {
    item { SectionTitle("Examples") }
    item {
      CodeCard(
        "Request contact tokens",
        "content call --uri content://ari.wap.bridge --method query_contacts" +
          " --extra name:s:Ari",
      )
    }
    item {
      CodeCard(
        "Send a message",
        "content call --uri content://ari.wap.bridge --method send" +
          " --extra token:s:TOKEN --extra 'text:s:Hello'",
      )
    }
    item {
      CodeCard(
        "Read the last messages",
        "content call --uri content://ari.wap.bridge --method read" +
          " --extra token:s:TOKEN --extra limit:i:20",
      )
    }
    item {
      CodeCard(
        "Read only some message types",
        "content call --uri content://ari.wap.bridge --method read" +
          " --extra token:s:TOKEN --extra limit:i:20" +
          " --extra types:s:text,image,reaction",
      )
    }
    item {
      CodeCard(
        "Fetch a message's media",
        "content call --uri content://ari.wap.bridge --method media" +
          " --extra token:s:TOKEN --extra id:s:MESSAGE_ID",
      )
    }
    item {
      CodeCard(
        "Send with an attachment",
        "content call --uri content://ari.wap.bridge --method send" +
          " --extra token:s:TOKEN --extra 'text:s:Caption'" +
          " --extra attachment:s:content://... --extra mime:s:image/jpeg",
      )
    }
    item {
      CodeCard(
        "Send a view-once image",
        "content call --uri content://ari.wap.bridge --method send" +
          " --extra token:s:TOKEN --extra attachment:s:content://..." +
          " --extra mime:s:image/jpeg --extra view_once:b:true",
      )
    }
    item {
      CodeCard(
        "Reply to a message",
        "content call --uri content://ari.wap.bridge --method send" +
          " --extra token:s:TOKEN --extra 'text:s:Reply'" +
          " --extra reply_to:s:MESSAGE_ID",
      )
    }
    item {
      CodeCard(
        "Reply with an attachment",
        "content call --uri content://ari.wap.bridge --method send" +
          " --extra token:s:TOKEN --extra 'text:s:Caption'" +
          " --extra attachment:s:content://... --extra mime:s:image/jpeg" +
          " --extra reply_to:s:MESSAGE_ID",
      )
    }
    item {
      CodeCard(
        "React to a message",
        "content call --uri content://ari.wap.bridge --method react" +
          " --extra token:s:TOKEN --extra id:s:MESSAGE_ID --extra emoji:s:👍",
      )
    }
    item {
      CodeCard(
        "List WhatsApp accounts",
        "content call --uri content://ari.wap.bridge --method sessions",
      )
    }
    item {
      CodeCard(
        "Select an account",
        "content call --uri content://ari.wap.bridge --method set_session" +
          " --extra session:s:1003",
      )
    }
    item {
      CodeCard(
        "Use WhatsApp's own activity",
        "am start -n " +
          "com.whatsapp/" +
          "com.whatsapp.voicemessaging.productinfra.VoiceMessagingActivity" +
          " -p com.whatsapp" +
          " -a com.google.android.voicesearch.SEND_MESSAGE_TO_CONTACTS" +
          " -t text/plain" +
          " -f 0x10000000" +
          " --es " +
          "com.google.android.voicesearch.extra.RECIPIENT_CONTACT_CHAT_ID " +
          "'JID'" +
          " --es com.google.android.voicesearch.extra.RECIPIENT_CONTACT_NAME " +
          "'Ari'" +
          " --es android.intent.extra.TEXT 'Hello'" +
          " --es ari.wap.AUTOSEND_TOKEN 'YOUR_MASTER_TOKEN'",
      )
    }

    item { SectionTitle("Filters for contact query") }
    item {
      DocCard(
        "name",
        "Prefix to match contact or group names. Example: --extra name:s:Ari",
      )
    }
    item {
      DocCard(
        "limit",
        "Maximum results. Example: --extra limit:i:20",
      )
    }

    item { SectionTitle("Options for send") }
    item {
      DocCard("token", "Bridge token returned by query_contacts")
    }
    item {
      DocCard(
        "text",
        "Message text, or the caption for an attachment. Example: --extra 'text:s:Hello'",
      )
    }
    item {
      DocCard(
        "attachment",
        "Content URI for an attachment. Example: --extra attachment:s:content://...",
      )
    }
    item {
      DocCard(
        "mime",
        "Attachment MIME type. Example: --extra mime:s:image/jpeg",
      )
    }
    item {
      DocCard(
        "reply_to",
        "Message id from read; sends as a reply. Example: --extra reply_to:s:MESSAGE_ID",
      )
    }
    item {
      DocCard(
        "view_once",
        "true to send an image as view-once. Example: --extra view_once:b:true",
      )
    }

    item { SectionTitle("Options for react") }
    item { DocCard("token", "Bridge token returned by query_contacts") }
    item { DocCard("id", "Message id from read") }
    item {
      DocCard(
        "emoji",
        "Reaction emoji; empty removes the reaction. Example: --extra emoji:s:👍",
      )
    }

    item { SectionTitle("Options for read") }
    item { DocCard("token", "Bridge token returned by query_contacts") }
    item {
      DocCard(
        "limit",
        "Number of messages to return. Example: --extra limit:i:20",
      )
    }
    item {
      DocCard(
        "types",
        "Comma-separated, case-insensitive type names: text, image, video," +
          " voice_note, audio, document, sticker, location, contact, poll, " +
          "reaction, deleted, system, call, unknown. Empty returns all; " +
          "unknown names are ignored. image includes view-once (42); video " +
          "includes captions and view-once (3/13/43); voice_note and audio " +
          "share 2/82 and split by PTT-/mime; reaction comes from " +
          "message_add_on 56; unknown includes 12/99/116 and add-ons " +
          "67/74/79. Example: --extra types:s:text,image",
      )
    }

    item { SectionTitle("Message shape") }
    item {
      DocCard(
        "id",
        "Opaque message key; use it for reply_to and the media method",
      )
    }
    item { DocCard("timestamp", "Epoch milliseconds") }
    item { DocCard("from_me", "true when this account sent the message") }
    item {
      DocCard(
        "sender",
        "Groups only: {name, token}; the token can be used with send",
      )
    }
    item { DocCard("type", "One of the type names above") }
    item {
      DocCard(
        "text",
        "Body, or the caption for image/video/document",
      )
    }
    item {
      DocCard(
        "media",
        "{id, mime, size, duration_s, width, height, filename, view_once};" +
          " pass media.id to the media method",
      )
    }
    item { DocCard("location", "{lat, lon, name}") }
    item { DocCard("reaction", "{emoji, target_id}") }
    item { DocCard("reply_to", "{id, from_me, type, text}") }
    item { DocCard("forwarded", "true when the message was forwarded") }
    item { DocCard("edited", "true when the message was edited") }

    item { SectionTitle("Options for media") }
    item { DocCard("token", "Bridge token returned by query_contacts") }
    item { DocCard("id", "media.id or message id from read") }
    item {
      DocCard(
        "reply",
        "{path, mime, size, filename, data?}; data is base64 for files up to 256 KiB",
      )
    }

    item { SectionTitle("Options for sessions") }
    item {
      DocCard(
        "session",
        "Account id from sessions; empty selects the most recent",
      )
    }

    item { SectionTitle("Broadcasts") }
    item {
      DocCard(
        "Broadcast messages",
        "Forward incoming messages to the handlers below",
      )
    }
    item {
      DocCard(
        "handlers",
        "One per line: package/.Receiver (exported), or just package for a " +
          "runtime receiver (e.g. AutoJS6)",
      )
    }
    item {
      DocCard(
        "payload",
        "ari.wap.MESSAGE with ari.wap.JSON = {name, token, message: [...]}",
      )
    }
    item { DocCard("token", "The token can be passed to send to reply") }

    item { SectionTitle("Options for send with an attachment") }
    item { DocCard("attachment", "Content URI for the media") }
    item { DocCard("mime", "Media MIME type, e.g. image/jpeg") }
    item { DocCard("reply_to", "Message id to quote") }
    item { DocCard("view_once", "true sends an image as view-once") }
    item {
      DocCard(
        "direct send",
        "Attachments always send directly; images arrive as images and " +
          "other media as documents, with the caption carried",
      )
    }

    item { SectionTitle("Options for the direct activity") }
    item {
      DocCard(
        "-n",
        "com.whatsapp/" +
          "com.whatsapp.voicemessaging.productinfra.VoiceMessagingActivity",
      )
    }
    item {
      DocCard(
        "-p",
        "com.whatsapp (must match the component; not the Google app package)",
      )
    }
    item {
      DocCard("-a", "com.google.android.voicesearch.SEND_MESSAGE_TO_CONTACTS")
    }
    item { DocCard("-t", "text/plain") }
    item { DocCard("RECIPIENT_CONTACT_CHAT_ID", "Target JID") }
    item {
      DocCard(
        "RECIPIENT_CONTACT_NAME",
        "Display name for the contact",
      )
    }
    item { DocCard("android.intent.extra.TEXT", "Message text") }
    item {
      DocCard(
        "ari.wap.AUTOSEND_TOKEN",
        "Must match the token on this screen; the literal MASTER is denied",
      )
    }

    item { SectionTitle("Security") }
    item {
      DocCard(
        "token",
        "Short-lived bridge token; it resolves to a JID",
      )
    }
    item {
      DocCard(
        "callers",
        "Same UID, root/shell when enabled in Settings, or any package " +
          "enabled in API permissions",
      )
    }
  }
}
