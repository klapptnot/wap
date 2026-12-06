package ari.wap

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject

enum class StepState { Pending, Running, Pass, Warn, Fail, Skipped }

data class TestStep(
  val name: String,
  val state: StepState = StepState.Pending,
  val detail: String = "",
  val millis: Long = 0,
)

// replies quote the first message of the same group
private enum class Group { Text, Image, Once }

private enum class Kind(
  val label: String,
  val slug: String,
  val group: Group,
  val image: Boolean,
  val hasText: Boolean,
) {
  Text("text", "text", Group.Text, false, true),
  Image("image", "image", Group.Image, true, false),
  ImageText("image + text", "image", Group.Image, true, true),
  Once("view-once image", "once", Group.Once, true, false),
  OnceText("view-once image + text", "once", Group.Once, true, true);

  val once: Boolean get() = group == Group.Once

  // the text (or caption) the test sends, so the read-back can be compared
  fun body(tag: String, reply: Boolean): String? =
    if (hasText) "WAP ${if (reply) "reply " else ""}$slug $tag" else null
}

private class Outcome(val state: StepState, val detail: String = "")

// runs the whole feature checklist against one contact, through the provider
class SelfTest(
  private val context: Context,
  private val target: ContactResult,
  private val session: String,
  private val call: (String, Bundle) -> Bundle,
  private val publish: (List<TestStep>) -> Unit,
  private val cancelled: () -> Boolean,
) {
  companion object {
    private const val WINDOW = 5
    private const val READ_TIMEOUT_MS = 25_000L
    private const val REACTION_TIMEOUT_MS = 10_000L
    private const val RATE_RETRIES = 8

    val names: List<String> =
      Kind.entries.map { "Send ${it.label}" } +
        "Read last $WINDOW" +
        Kind.entries.map { "Reply: ${it.label}" } +
        "Verify replies" +
        "React to last message"
  }

  private val kinds = Kind.entries
  private val tag =
    (System.currentTimeMillis() % 100_000).toString().padStart(5, '0')
  private val steps = names.map { TestStep(it) }.toMutableList()
  private var cursor = 0
  private var firstWindow = emptyList<JSONObject>()

  fun run() {
    publish(steps.toList())
    cleanOldImages()

    for (kind in kinds) {
      step { send(kind, reply = false, replyTo = null) }
    }

    step {
      val (list, problems) =
        poll {
          mismatches(
            it,
            List(kinds.size) { null },
            false,
          )
        }
      firstWindow = list
      verdict(problems, "all $WINDOW as expected")
    }

    val sources = kinds.map { firstOf(firstWindow, it.group) }
    kinds.forEachIndexed { i, kind ->
      step {
        val source = sources[i]
        if (source == null) {
          Outcome(
            StepState.Skipped,
            "no ${kind.group.name.lowercase()} to quote",
          )
        } else {
          send(kind, reply = true, replyTo = source)
        }
      }
    }

    step {
      val (_, problems) = poll { mismatches(it, sources, true) }
      verdict(problems, "all $WINDOW quote the first of their kind")
    }

    step { reactToLast() }
  }

  private fun step(block: () -> Outcome) {
    val i = cursor++
    if (cancelled()) {
      set(i, StepState.Skipped, "stopped", 0)
      return
    }
    set(i, StepState.Running, "", 0)
    val start = SystemClock.elapsedRealtime()
    val out =
      try {
        block()
      } catch (t: Throwable) {
        Outcome(StepState.Fail, "${t.javaClass.simpleName}: ${t.message}")
      }
    set(i, out.state, out.detail, SystemClock.elapsedRealtime() - start)
  }

  private fun set(i: Int, state: StepState, detail: String, millis: Long) {
    steps[i] = steps[i].copy(state = state, detail = detail, millis = millis)
    publish(steps.toList())
  }

  private fun verdict(problems: List<String>, ok: String): Outcome =
    if (problems.isEmpty()) {
      Outcome(StepState.Pass, ok)
    } else {
      val more = if (problems.size > 3) "\n+${problems.size - 3} more" else ""
      Outcome(StepState.Fail, problems.take(3).joinToString("\n") + more)
    }

  // ---- send ----

  private fun send(kind: Kind, reply: Boolean, replyTo: String?): Outcome {
    val extras =
      Bundle().apply {
        putString("token", target.token)
        putString("session", session)
        kind.body(tag, reply)?.let { putString("text", it) }
        if (kind.image) {
          putString("attachment", makeImage(kind, reply).toString())
          putString("mime", "image/jpeg")
          if (kind.once) putString("view_once", "true")
        }
        if (replyTo != null) putString("reply_to", replyTo)
      }
    // the bridge rate-limits per token, so wait it out instead of failing
    repeat(RATE_RETRIES) {
      val err = call("send", extras).getString(Bridge.EXTRA_ERROR)
      if (err == null) {
        return Outcome(StepState.Pass, if (reply) "sent as reply" else "sent")
      }
      if (err != "rate limited") return Outcome(StepState.Fail, err)
      Thread.sleep(1000)
    }
    return Outcome(StepState.Fail, "rate limited")
  }

  // ---- read and compare ----

  private fun readLast(limit: Int): List<JSONObject> {
    val res =
      call(
        "read",
        Bundle().apply {
          putString("token", target.token)
          putInt("limit", limit)
          putString("session", session)
        },
      )
    res.getString(Bridge.EXTRA_ERROR)?.let { error(it) }
    val json = res.getString(Bridge.EXTRA_MESSAGES) ?: error("empty reply")
    val arr = JSONArray(json)
    // the provider returns newest first, so order oldest to newest here
    return (0 until arr.length()).map { arr.getJSONObject(it) }.sortedBy {
      it.optLong("timestamp")
    }
  }

  // messages land in the db a moment after the send returns, so keep reading
  private fun poll(
    check: (List<JSONObject>) -> List<String>,
  ): Pair<List<JSONObject>, List<String>> {
    val deadline = SystemClock.elapsedRealtime() + READ_TIMEOUT_MS
    while (true) {
      val list = readLast(WINDOW)
      val problems = check(list)
      val late = SystemClock.elapsedRealtime() >= deadline
      if (problems.isEmpty() || late || cancelled()) return list to problems
      Thread.sleep(1500)
    }
  }

  private fun mismatches(
    list: List<JSONObject>,
    replyTo: List<String?>,
    reply: Boolean,
  ): List<String> {
    if (list.size < kinds.size) {
      return listOf("only ${list.size} of ${kinds.size} messages")
    }
    val last = list.takeLast(kinds.size)
    val out = mutableListOf<String>()
    kinds.forEachIndexed { i, kind ->
      val p = problems(kind, last[i], reply, replyTo[i])
      if (p.isNotEmpty()) {
        out += "#${i + 1} ${kind.label}: ${p.joinToString(", ")}"
      }
    }
    return out
  }

  private fun problems(
    kind: Kind,
    m: JSONObject,
    reply: Boolean,
    replyTo: String?,
  ): List<String> {
    val out = mutableListOf<String>()
    if (!m.optBoolean("from_me")) out += "not from me"
    val type = m.optString("type")
    val wantType = if (kind.image) "image" else "text"
    if (type != wantType) out += "type $type"

    val text = m.optString("text")
    val want = kind.body(tag, reply)
    if (want != null && text != want) out += "text \"${text.take(24)}\""
    if (want == null && text.isNotEmpty()) out += "unexpected text"

    val media = m.optJSONObject("media")
    if (kind.image) {
      if (media == null) {
        out += "no media"
      } else {
        val mime = media.optString("mime")
        if (!mime.startsWith("image/")) out += "mime $mime"
        val once = media.optBoolean("view_once")
        if (once !=
          kind.once
        ) {
          out += if (kind.once) "not view-once" else "view-once"
        }
      }
    } else if (media != null) {
      out += "has media"
    }

    val quoted = m.optJSONObject("reply_to")?.optString("id").orEmpty()
    if (replyTo == null) {
      if (quoted.isNotEmpty()) out += "unexpected reply"
    } else if (quoted != replyTo) {
      out += "reply_to ${quoted.ifEmpty { "none" }.take(8)}"
    }
    return out
  }

  private fun firstOf(list: List<JSONObject>, group: Group): String? =
    list
      .firstOrNull { m ->
        val media = m.optJSONObject("media")
        when (group) {
          Group.Text -> m.optString("type") == "text" && media == null
          Group.Image -> media != null && !media.optBoolean("view_once")
          Group.Once -> media?.optBoolean("view_once") == true
        }
      }?.optString("id")
      ?.ifEmpty { null }

  // ---- react ----

  private fun reactToLast(): Outcome {
    // reactions are not chat messages, so they cannot be reacted to
    val last =
      readLast(WINDOW).lastOrNull {
        it.optString("type") != "reaction" && it.optString("id").isNotEmpty()
      } ?: return Outcome(StepState.Fail, "no messages")
    val id = last.optString("id")
    val res =
      call(
        "react",
        Bundle().apply {
          putString("token", target.token)
          putString("id", id)
          putString("emoji", "👍")
          putString("session", session)
        },
      )
    res
      .getString(
        Bridge.EXTRA_ERROR,
      )?.let { return Outcome(StepState.Fail, it) }

    val deadline = SystemClock.elapsedRealtime() + REACTION_TIMEOUT_MS
    while (true) {
      val seen =
        readLast(WINDOW * 2).any {
          it.optString("type") == "reaction" &&
            it.optJSONObject("reaction")?.optString("target_id") == id
        }
      if (seen) return Outcome(StepState.Pass, "👍 on the last message")
      if (SystemClock.elapsedRealtime() >= deadline || cancelled()) break
      Thread.sleep(1500)
    }
    return Outcome(
      StepState.Warn,
      "sent, but the reaction was not seen in the db",
    )
  }

  // ---- test images ----

  private fun imageCollection(): Uri =
    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

  // old runs are removed so Pictures/WAP-tests never grows past one run
  private fun cleanOldImages() {
    try {
      context.contentResolver.delete(
        imageCollection(),
        "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
        arrayOf("wap-test-%"),
      )
    } catch (_: Throwable) {
      // files from an older install cannot be deleted without a prompt
    }
  }

  // a MediaStore image is what WhatsApp's own gallery picker would hand it
  private fun makeImage(kind: Kind, reply: Boolean): Uri {
    val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.rgb(0x39, 0xC5, 0xBB))
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        textSize = 52f
      }
    canvas.drawText("WAP test $tag", 256f, 230f, paint)
    paint.textSize = 30f
    canvas.drawText(
      kind.label + if (reply) " (reply)" else "",
      256f,
      290f,
      paint,
    )

    val resolver = context.contentResolver
    val suffix = if (reply) "-reply" else ""
    val name = "wap-test-$tag-${kind.name.lowercase()}$suffix.jpg"
    val uri =
      resolver.insert(
        imageCollection(),
        ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, name)
          put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
          put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/WAP-tests")
          put(MediaStore.MediaColumns.IS_PENDING, 1)
        },
      ) ?: error("could not create the test image")
    val written =
      resolver.openOutputStream(uri)?.use {
        bmp.compress(Bitmap.CompressFormat.JPEG, 90, it)
      }
    if (written != true) error("could not write the test image")
    resolver.update(
      uri,
      ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
      null,
      null,
    )
    bmp.recycle()
    return uri
  }
}
