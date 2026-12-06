package ari.wap

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private const val CALL = "content call --uri content://ari.wap.bridge"

// vertical padding of one param row, tighter than a full card
private val ParamPadding = 12.dp

private class Example(val title: String, val args: String = "")

private class Param(
  val name: String,
  val type: String,
  val desc: String,
  val optional: Boolean = true,
  val example: String? = null,
)

private class TypeBlock(val label: String, val ts: String)

private class Section(
  // label on the jump chip, also the section title
  val chip: String,
  val summary: String,
  // the `content call --method` name; null for sections that are not methods
  val method: String? = null,
  val examples: List<Example> = emptyList(),
  val params: List<Param> = emptyList(),
  val types: List<TypeBlock> = emptyList(),
)

private val Sections =
  listOf(
    Section(
      chip = "Overview",
      summary =
        "Every call returns a Bundle: one payload key on success, " +
          "ari.wap.ERROR on failure.",
      types =
        listOf(
          TypeBlock(
            "Reply",
            """
            // failure
            type Failure = { "ari.wap.ERROR": ApiError };

            // success: JSON text under a per-method key, or just ok
            type Success =
              | { ok: true }
              | { "ari.wap.JSON": string }
              | { "ari.wap.MESSAGES": string }
              | { "ari.wap.MEDIA_JSON": string }
              | { "ari.wap.REACT_JSON": string };
            """.trimIndent(),
          ),
          TypeBlock(
            "Errors",
            """
            type ApiError =
              | "module inactive"
              | "no context"
              | "caller not allowed"
              | "unknown method"
              | "missing token"
              | "missing id"
              | "missing token/jid/phone"
              | "unknown or expired token"
              | "rate limited"
              | "empty text"
              | "text too long"
              | "bad phone"
              | "hook did not answer"
              | "empty reply"
              | "bad hook reply"
              // hook-side errors, passed through as-is
              | "contact databases unavailable"
              | "chat not found"
              | "chat jid not found"
              | "message schema mismatch"
              | "message not found"
              | "media not found"
              | "media not downloaded"
              | "missing emoji"
              | "bad jid"
              | "no classloader"
              | "media store unavailable"
              | "image sender unavailable"
              | "media sender unavailable"
              | "reaction sender unavailable"
              | "text sender unavailable"
              | "missing jid or id"
              | "missing jid, id or emoji"
              | "missing jid or attachment"
              | "missing jid or text";
            """.trimIndent(),
          ),
        ),
    ),
    Section(
      chip = "query_contacts",
      method = "query_contacts",
      summary =
        "Search contacts and groups by name prefix. Returns the tokens the " +
          "other methods take.",
      examples =
        listOf(Example("Request contact tokens", " --extra name:s:Ari")),
      params =
        listOf(
          Param(
            "name",
            "string",
            "Prefix to match contact or group names",
            example = "name:s:Ari",
          ),
          Param("limit", "int", "Maximum results", example = "limit:i:20"),
          Param(
            "session",
            "string",
            "Account id for this call, see sessions",
            example = "session:s:1003",
          ),
        ),
      types = listOf(TypeBlock("Returns · ari.wap.JSON", "Contact[]")),
    ),
    Section(
      chip = "send",
      method = "send",
      summary = "Send text or an attachment, optionally as a reply.",
      examples =
        listOf(
          Example(
            "Send a message",
            " --extra token:s:TOKEN --extra 'text:s:Hello'",
          ),
          Example(
            "Send with an attachment",
            " --extra token:s:TOKEN --extra 'text:s:Caption'" +
              " --extra attachment:s:content://... --extra mime:s:image/jpeg",
          ),
          Example(
            "Send a view-once image",
            " --extra token:s:TOKEN --extra attachment:s:content://..." +
              " --extra mime:s:image/jpeg --extra view_once:b:true",
          ),
          Example(
            "Reply to a message",
            " --extra token:s:TOKEN --extra 'text:s:Reply'" +
              " --extra reply_to:s:MESSAGE_ID",
          ),
          Example(
            "Reply with an attachment",
            " --extra token:s:TOKEN --extra 'text:s:Caption'" +
              " --extra attachment:s:content://... --extra mime:s:image/jpeg" +
              " --extra reply_to:s:MESSAGE_ID",
          ),
        ),
      params =
        listOf(
          Param(
            "token",
            "string",
            "Bridge token from query_contacts (preferred)",
            example = "token:s:TOKEN",
          ),
          Param(
            "jid",
            "string",
            "Raw JID, when there is no token",
            example = "jid:s:123@s.whatsapp.net",
          ),
          Param(
            "phone",
            "string",
            "Phone number, when there is no token or jid",
            example = "phone:s:+15551234567",
          ),
          Param(
            "text",
            "string",
            "Message text, or the caption for an attachment",
            example = "text:s:Hello",
          ),
          Param(
            "attachment",
            "uri",
            "Content URI of the file to send",
            example = "attachment:s:content://...",
          ),
          Param(
            "mime",
            "string",
            "Attachment MIME type",
            example = "mime:s:image/jpeg",
          ),
          Param(
            "reply_to",
            "string",
            "Message id from read; sends as a reply",
            example = "reply_to:s:MESSAGE_ID",
          ),
          Param(
            "view_once",
            "boolean",
            "Send an image as view-once",
            example = "view_once:b:true",
          ),
          Param(
            "session",
            "string",
            "Account id for this call, see sessions",
            example = "session:s:1003",
          ),
        ),
      types = listOf(TypeBlock("Returns · ok", "{ ok: true }")),
    ),
    Section(
      chip = "read",
      method = "read",
      summary = "Read the latest messages of a chat.",
      examples =
        listOf(
          Example(
            "Read the last messages",
            " --extra token:s:TOKEN --extra limit:i:20",
          ),
          Example(
            "Read only some message types",
            " --extra token:s:TOKEN --extra limit:i:20" +
              " --extra types:s:text,image,reaction",
          ),
        ),
      params =
        listOf(
          Param(
            "token",
            "string",
            "Bridge token from query_contacts",
            optional = false,
            example = "token:s:TOKEN",
          ),
          Param(
            "limit",
            "int",
            "Number of messages; defaults to the read limit in Settings",
            example = "limit:i:20",
          ),
          Param(
            "types",
            "string",
            "Comma-separated MessageType names, case-insensitive. Empty " +
              "returns all; unknown names are ignored",
            example = "types:s:text,image",
          ),
          Param(
            "session",
            "string",
            "Account id for this call, see sessions",
            example = "session:s:1003",
          ),
        ),
      types =
        listOf(
          TypeBlock("Returns · ari.wap.MESSAGES", "Message[]"),
          TypeBlock(
            "Type filter codes",
            """
            // WhatsApp message codes behind each filter name
            image       // includes view-once (42)
            video       // includes captions and view-once (3, 13, 43)
            voice_note  // 2 / 82, split from audio by the PTT- name
            audio       // 2 / 82, split from voice_note by mime
            reaction    // message_add_on 56
            unknown     // 12, 99, 116 and add-ons 67, 74, 79
            """.trimIndent(),
          ),
        ),
    ),
    Section(
      chip = "media",
      method = "media",
      summary = "Fetch the file behind a message.",
      examples =
        listOf(
          Example(
            "Fetch a message's media",
            " --extra token:s:TOKEN --extra id:s:MESSAGE_ID",
          ),
        ),
      params =
        listOf(
          Param(
            "token",
            "string",
            "Bridge token from query_contacts",
            optional = false,
            example = "token:s:TOKEN",
          ),
          Param(
            "id",
            "string",
            "media.id or message id from read",
            optional = false,
            example = "id:s:MESSAGE_ID",
          ),
        ),
      types =
        listOf(
          TypeBlock(
            "Returns · ari.wap.MEDIA_JSON",
            """
            type MediaReply = {
              path: string;
              mime?: string;
              size: number;
              filename?: string;
              uri?: string; // content://com.whatsapp.provider.media/item/...
            };
            """.trimIndent(),
          ),
        ),
    ),
    Section(
      chip = "react",
      method = "react",
      summary = "React to a message, or remove your reaction.",
      examples =
        listOf(
          Example(
            "React to a message",
            " --extra token:s:TOKEN --extra id:s:MESSAGE_ID --extra emoji:s:👍",
          ),
        ),
      params =
        listOf(
          Param(
            "token",
            "string",
            "Bridge token from query_contacts",
            optional = false,
            example = "token:s:TOKEN",
          ),
          Param(
            "id",
            "string",
            "Message id from read",
            optional = false,
            example = "id:s:MESSAGE_ID",
          ),
          Param(
            "emoji",
            "string",
            "Reaction emoji; empty removes the reaction",
            example = "emoji:s:👍",
          ),
          Param(
            "session",
            "string",
            "Account id for this call, see sessions",
            example = "session:s:1003",
          ),
        ),
      types =
        listOf(
          TypeBlock(
            "Returns · ari.wap.REACT_JSON",
            "{ ok: true; id: string; emoji: string }",
          ),
        ),
    ),
    Section(
      chip = "sessions",
      method = "sessions",
      summary = "List the WhatsApp accounts on the device.",
      examples = listOf(Example("List WhatsApp accounts")),
      types =
        listOf(
          TypeBlock(
            "Returns · ari.wap.JSON",
            "{ session_id: string; profile_name: string }[]",
          ),
        ),
    ),
    Section(
      chip = "set_session",
      method = "set_session",
      summary = "Pick the account every call uses by default.",
      examples =
        listOf(
          Example("Select an account", " --extra session:s:1003"),
        ),
      params =
        listOf(
          Param(
            "session",
            "string",
            "Account id from sessions; empty selects the most recent",
            example = "session:s:1003",
          ),
        ),
      types = listOf(TypeBlock("Returns · ok", "{ ok: true }")),
    ),
    Section(
      chip = "Broadcasts",
      summary = "Forward incoming messages to the handlers you configure.",
      params =
        listOf(
          Param(
            "handlers",
            "",
            "One per line: package/.Receiver (exported), or just package " +
              "for a runtime receiver (e.g. AutoJS6)",
          ),
        ),
      types =
        listOf(
          TypeBlock(
            "Intent ari.wap.MESSAGE · extra ari.wap.JSON",
            """
            type Broadcast = {
              name: string;
              token: string; // pass it to send to reply
              // same Message shape, but sender is { jid, name } here
              message: Message[];
            };
            """.trimIndent(),
          ),
        ),
    ),
    Section(
      chip = "Security",
      summary = "Who can call the bridge, and what a token is.",
      params =
        listOf(
          Param("token", "", "Short-lived bridge token; it resolves to a JID"),
          Param(
            "callers",
            "",
            "Same UID, root/shell when enabled in Settings, or any package " +
              "enabled in API permissions",
          ),
        ),
    ),
    Section(
      chip = "Types",
      summary = "Shapes shared by the replies above.",
      types =
        listOf(
          TypeBlock(
            "Contact",
            """
            type Contact = {
              name: string;
              token: string; // short-lived
              is_group: boolean;
              is_business: boolean;
              has_chat: boolean;
            };
            """.trimIndent(),
          ),
          TypeBlock(
            "Message",
            """
            type Message = {
              id: string; // opaque; use it for reply_to and media
              timestamp: number; // epoch ms
              from_me: boolean;
              sender?: { name: string; token: string }; // groups only
              type: MessageType;
              text?: string; // body, or caption of image/video/document
              media?: Media;
              location?: { lat: number; lon: number; name?: string };
              reaction?: { emoji: string; target_id: string };
              reply_to?: {
                id: string;
                from_me: boolean;
                type: MessageType;
                text?: string;
              };
              forwarded?: true;
              edited?: true;
            };
            """.trimIndent(),
          ),
          TypeBlock(
            "Media",
            """
            type Media = {
              id: string; // pass it to the media method
              mime: string;
              size?: number;
              duration_s?: number;
              width?: number;
              height?: number;
              filename?: string;
              view_once?: true;
            };
            """.trimIndent(),
          ),
          TypeBlock(
            "MessageType",
            """
            type MessageType =
              | "text" | "image" | "video" | "voice_note" | "audio"
              | "document" | "sticker" | "location" | "contact" | "poll"
              | "reaction" | "deleted" | "system" | "call" | "unknown";
            """.trimIndent(),
          ),
        ),
    ),
  )

@Composable
fun ApiReferenceScreen() {
  val state = rememberLazyListState()
  val scope = rememberCoroutineScope()
  Column(Modifier.fillMaxSize()) {
    // jump chips stay outside the list so they never scroll away
    LazyRow(
      modifier = Modifier.padding(top = Dimens.ScreenPadding),
      contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding),
      horizontalArrangement = Arrangement.spacedBy(Dimens.InlineSpacing),
    ) {
      itemsIndexed(Sections) { index, section ->
        AssistChip(
          onClick = { scope.launch { state.animateScrollToItem(index) } },
          label = { Text(section.chip) },
        )
      }
    }
    LazyColumn(
      state = state,
      modifier = Modifier.fillMaxWidth().weight(1f),
      contentPadding =
        PaddingValues(
          start = Dimens.ScreenPadding,
          end = Dimens.ScreenPadding,
          bottom = Dimens.ScreenBottomInset,
        ),
      verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
    ) {
      items(Sections, key = { it.chip }) { SectionBlock(it) }
    }
  }
}

@Composable
private fun SectionBlock(section: Section) {
  Column(verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing)) {
    Column(
      Modifier.padding(start = Dimens.XsPadding, top = Dimens.SectionTitleTop),
    ) {
      Text(
        section.chip,
        style =
          if (section.method != null) {
            MaterialTheme.typography.titleLarge.copy(
              fontFamily = FontFamily.Monospace,
            )
          } else {
            MaterialTheme.typography.titleLarge
          },
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        section.summary,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Dimens.XxsPadding),
      )
    }
    section.examples.forEach { e ->
      CodeCard(e.title, "$CALL --method ${section.method}${e.args}")
    }
    if (section.params.isNotEmpty()) {
      SubLabel("Params")
      RowGroup {
        section.params.forEach { p -> row { shape -> ParamRow(p, shape) } }
      }
    }
    section.types.forEach { TypeCard(it) }
  }
}

@Composable
private fun SubLabel(text: String) {
  Text(
    text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(start = Dimens.XsPadding),
  )
}

@Composable
private fun ParamRow(p: Param, shape: Shape) {
  WapCard(shape = shape, verticalPadding = ParamPadding) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        // TS style: a trailing ? marks an optional param
        p.name + if (p.optional && p.type.isNotEmpty()) "?" else "",
        style =
          MaterialTheme.typography.titleSmall.copy(
            fontFamily = FontFamily.Monospace,
          ),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.weight(1f),
      )
      if (p.type.isNotEmpty()) {
        Text(
          p.type,
          style =
            MaterialTheme.typography.labelMedium.copy(
              fontFamily = FontFamily.Monospace,
            ),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Text(
      p.desc,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(top = Dimens.XxsPadding),
    )
    if (p.example != null) {
      Text(
        "--extra ${p.example}",
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
          ),
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(top = Dimens.XsPadding),
      )
    }
  }
}

@Composable
private fun TypeCard(block: TypeBlock) {
  WapCard {
    Text(
      block.label,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      highlightTs(block.ts),
      style =
        MaterialTheme.typography.bodySmall.copy(
          fontFamily = FontFamily.Monospace,
        ),
      color = MaterialTheme.colorScheme.onSurface,
      // types are wide, so scroll sideways instead of wrapping mid-union
      softWrap = false,
      modifier =
        Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(top = Dimens.InlineSpacing),
    )
  }
}

// comments first so strings inside them are not styled twice
private val TsToken =
  Regex(
    """//[^\n]*|"[^"]*"|\btype(?= [A-Z])|\b(?:string|number|boolean|true)\b""",
  )

@Composable
private fun highlightTs(ts: String): AnnotatedString {
  val comment = MaterialTheme.colorScheme.outline
  val literal = MaterialTheme.colorScheme.tertiary
  val keyword = MaterialTheme.colorScheme.primary
  return remember(ts, comment, literal, keyword) {
    buildAnnotatedString {
      var last = 0
      for (m in TsToken.findAll(ts)) {
        append(ts.substring(last, m.range.first))
        val color =
          when {
            m.value.startsWith("//") -> comment
            m.value.startsWith("\"") -> literal
            else -> keyword
          }
        withStyle(SpanStyle(color = color)) { append(m.value) }
        last = m.range.last + 1
      }
      append(ts.substring(last))
    }
  }
}
