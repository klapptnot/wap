package ari.wap

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.libxposed.service.XposedService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject

data class LogLine(val text: String, val kind: Int,)

data class UiMessage(val id: Long, val text: String,)

data class WapSettings(
  val hookEnabled: Boolean = true,
  val logMax: Int = Settings.DEF_LOG_MAX,
  val logChars: Int = Settings.DEF_LOG_CHARS,
  val bridgeTtl: Int = Bridge.DEF_TTL,
  val bridgeRate: Int = Settings.DEF_BRIDGE_RATE,
  val contactLimit: Int = Settings.DEF_CONTACT_LIMIT,
  val readLimit: Int = Settings.DEF_READ_LIMIT,
  val cacheMinutes: Int = Settings.DEF_CACHE_MINUTES,
  val queryTimeout: Int = Settings.DEF_QUERY_TIMEOUT,
  val readyTtl: Int = Settings.DEF_READY_TTL,
  val warmup: Int = Settings.DEF_WARMUP,
  val autoLaunch: Boolean = Settings.DEF_AUTO_LAUNCH,
  val allowShell: Boolean = Settings.DEF_ALLOW_SHELL,
)

data class AutoSendSettings(
  val broadcastEnabled: Boolean = false,
  val broadcastHandlers: String = "",
  val maxLen: Int = AutoSend.DEF_MAX_LEN,
)

data class Session(val id: String, val label: String,)

data class AppEntry(val packageName: String, val label: String, val allowed: Boolean,)

data class FeatureEntry(val name: String, val index: Int, val persists: Boolean,)

data class StatusCheck(val name: String, val found: Boolean, val detail: String,)

data class ContactResult(
  val name: String,
  val token: String,
  val group: Boolean,
  val business: Boolean,
  val hasChat: Boolean,
)

data class MappingStatus(
  val version: String,
  val mapping: String,
  val exact: Boolean,
  val featureFlag: String,
  val featureFlagDynamic: Boolean,
  val defaultSmali: String,
)

enum class ThemeMode(val key: String, val label: String,) {
  System("system", "System"),
  Light("light", "Light"),
  Dark("dark", "Dark"),
  Amoled("amoled", "AMOLED"),
}

class WapController(private val context: Context,) {
  companion object {
    const val GROUP = "config"
    const val UI_PREFS = "ui"

    private const val WHATSAPP = "com.whatsapp"
    private const val LSPOSED_CODE = "5776733"
  }

  private val main = Handler(Looper.getMainLooper())
  private val uiPrefs = context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)

  var service by mutableStateOf<XposedService?>(null)
    private set
  var active by mutableStateOf(false)
    private set
  var message by mutableStateOf<UiMessage?>(null)

  var dynamicColors by mutableStateOf(uiPrefs.getBoolean("dynamic", true))
    private set
  var themeMode by mutableStateOf(readThemeMode())
    private set

  var settings by mutableStateOf(WapSettings())
    private set
  var autoSend by mutableStateOf(AutoSendSettings())
    private set

  var features by mutableStateOf<List<FeatureEntry>>(emptyList())
    private set
  var enabledFeatures by mutableStateOf<Set<String>>(emptySet())
    private set
  var featuresDefault by mutableStateOf(false)
    private set

  var sessions by mutableStateOf<List<Session>>(emptyList())
    private set
  var selectedSession by mutableStateOf("")
    private set

  var apps by mutableStateOf<List<AppEntry>>(emptyList())
    private set
  var allowedPackages by mutableStateOf<Set<String>>(emptySet())
    private set

  var statusChecks by mutableStateOf<List<StatusCheck>>(emptyList())
    private set
  var testSession by mutableStateOf("")
    private set
  var testQuery by mutableStateOf("")
    private set
  var testResult by mutableStateOf("")
    private set
  var contactResults by mutableStateOf<List<ContactResult>>(emptyList())
    private set
  var mapping by mutableStateOf<MappingStatus?>(null)
    private set

  var rootAvailable by mutableStateOf(false)
    private set

  val logLines = mutableStateListOf<LogLine>()

  private val logReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(ctx: Context?, intent: Intent?) {
        if (intent == null) return
        if (Features.ACTION_FEATURES == intent.action) {
          mergeFeatures(intent.getStringExtra("features"))
          return
        }
        val msg = intent.getStringExtra("msg") ?: return
        addLog(msg.take(settings.logChars), intent.getIntExtra("kind", 0))
      }
    }

  fun attach() {
    val filter =
      IntentFilter(Features.ACTION_LOG).apply {
        addAction(Features.ACTION_FEATURES)
      }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      context.registerReceiver(logReceiver, filter, Context.RECEIVER_EXPORTED)
    } else {
      context.registerReceiver(logReceiver, filter)
    }
    loadLocal()
    checkRoot()
  }

  fun detach() {
    try {
      context.unregisterReceiver(logReceiver)
    } catch (_: Throwable) {
    }
  }

  fun onServiceBind(s: XposedService) {
    service = s
    active = true
    loadAll()
    addLog("Working: module active, config loaded", 1)
  }

  fun onServiceDied(s: XposedService) {
    service = null
    active = false
    addLog("Not working: module inactive", 2)
  }

  fun notify(text: String) {
    message = UiMessage(System.nanoTime(), text)
  }

  // data for the future StatusScreen: which mapping is in use and whether the
  // feature-flag method was found statically or by the Dex search
  fun mappingStatus(): String {
    try {
      val pi = context.packageManager.getPackageInfo(WHATSAPP, 0)
      Adapter.setVersion(pi.versionName)
    } catch (_: Throwable) {
    }
    return Adapter.statusJson()
  }

  fun clearLog() {
    logLines.clear()
  }

  fun addLog(text: String, kind: Int) {
    val stamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
    logLines.add(LogLine("$stamp $text", kind))
    while (logLines.size > settings.logMax) logLines.removeAt(0)
  }

  private fun remote(): SharedPreferences? = service?.getRemotePreferences(GROUP)

  private fun loadLocal() {
    dynamicColors = uiPrefs.getBoolean("dynamic", true)
    themeMode = readThemeMode()
  }

  private fun readThemeMode(): ThemeMode {
    val stored = uiPrefs.getString("theme_mode", null)
    return ThemeMode.entries.firstOrNull { it.key == stored }
      ?: if (uiPrefs.getBoolean("amoled", false)) {
        ThemeMode.Amoled
      } else {
        ThemeMode.System
      }
  }

  private fun loadAll() {
    loadSettings()
    loadAutoSend()
    loadFeatures()
    loadSessions()
    loadPermissions()
  }

  private fun loadSettings() {
    val p = remote() ?: return
    settings =
      WapSettings(
        hookEnabled = p.getBoolean("enabled", true),
        logMax =
          Settings.getInt(
            p,
            Settings.KEY_LOG_MAX,
            Settings.DEF_LOG_MAX,
            10,
            500,
          ),
        logChars =
          Settings.getInt(
            p,
            Settings.KEY_LOG_CHARS,
            Settings.DEF_LOG_CHARS,
            100,
            1000,
          ),
        bridgeTtl =
          Settings.getInt(
            p,
            Bridge.KEY_TTL,
            Bridge.DEF_TTL,
            1,
            1440,
          ),
        bridgeRate =
          Settings.getInt(
            p,
            Settings.KEY_BRIDGE_RATE,
            Settings.DEF_BRIDGE_RATE,
            0,
            60,
          ),
        contactLimit =
          Settings.getInt(
            p,
            Settings.KEY_CONTACT_LIMIT,
            Settings.DEF_CONTACT_LIMIT,
            10,
            200,
          ),
        readLimit =
          Settings.getInt(
            p,
            Settings.KEY_READ_LIMIT,
            Settings.DEF_READ_LIMIT,
            5,
            100,
          ),
        cacheMinutes =
          Settings.getInt(
            p,
            Settings.KEY_CACHE_MINUTES,
            Settings.DEF_CACHE_MINUTES,
            0,
            60,
          ),
        queryTimeout =
          Settings.getInt(
            p,
            Settings.KEY_QUERY_TIMEOUT,
            Settings.DEF_QUERY_TIMEOUT,
            1,
            30,
          ),
        readyTtl =
          Settings.getInt(
            p,
            Settings.KEY_READY_TTL,
            Settings.DEF_READY_TTL,
            5,
            120,
          ),
        warmup =
          Settings.getInt(
            p,
            Settings.KEY_WARMUP,
            Settings.DEF_WARMUP,
            1,
            15,
          ),
        autoLaunch =
          Settings.getBool(
            p,
            Settings.KEY_AUTO_LAUNCH,
            Settings.DEF_AUTO_LAUNCH,
          ),
        allowShell =
          Settings.getBool(
            p,
            Settings.KEY_ALLOW_SHELL,
            Settings.DEF_ALLOW_SHELL,
          ),
      )
  }

  private fun loadAutoSend() {
    val p = remote() ?: return
    autoSend =
      AutoSendSettings(
        broadcastEnabled = p.getBoolean(AutoSend.KEY_BROADCAST_ENABLED, false),
        broadcastHandlers = p.getString(AutoSend.KEY_BROADCAST_HANDLERS, "") ?: "",
        maxLen =
          Settings.getInt(
            p,
            AutoSend.KEY_MAX_LEN,
            AutoSend.DEF_MAX_LEN,
            100,
            8192,
          ),
      )
  }

  private fun loadFeatures() {
    val p = remote() ?: return
    val disc = p.getString(Features.KEY_DISCOVERED, "") ?: ""
    val on =
      p.getString(Features.KEY_ENABLED, Features.DEF_ENABLED)
        ?: Features.DEF_ENABLED
    features =
      Features
        .parseDiscovered(disc)
        .values
        .map { FeatureEntry(it.name, it.index, it.persists) }
        .sortedBy { it.index }
    enabledFeatures = Features.parseNames(on)
    featuresDefault = p.getBoolean(Features.KEY_DEFAULT, false)
  }

  private fun loadSessions() {
    val s = service ?: return
    val remote = s.getRemotePreferences(GROUP)
    Thread(
      {
        val res = Bridge.sessions(context.applicationContext, remote)
        val json = res.getString(Bridge.EXTRA_JSON) ?: return@Thread
        try {
          val arr = JSONArray(json)
          val list =
            buildList {
              for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("session_id")
                if (id.isEmpty()) continue
                val name = o.optString("profile_name")
                add(Session(id, "$name ($id)"))
              }
            }
          main.post {
            sessions = list
            selectedSession = remote.getString(Bridge.KEY_SESSION, "") ?: ""
          }
        } catch (_: Exception) {
        }
      },
      "wap-sessions",
    ).start()
  }

  private fun loadPermissions() {
    val s = service ?: return
    val remote = s.getRemotePreferences(GROUP)
    val allowed = Features.parseNames(remote.getString(Bridge.KEY_ALLOWED, ""))
    Thread(
      {
        val pm = context.packageManager
        val list =
          try {
            pm
              .getInstalledPackages(0)
              .mapNotNull { info ->
                val pkg = info.packageName
                if (pkg == context.packageName) return@mapNotNull null
                val ai = info.applicationInfo
                val system =
                  ai != null && (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (system && pkg !in allowed) return@mapNotNull null
                AppEntry(pkg, appLabel(pm, info), pkg in allowed)
              }.sortedWith(
                compareByDescending<AppEntry> { it.allowed }
                  .thenBy { it.label.lowercase(Locale.getDefault()) },
              )
          } catch (_: Throwable) {
            emptyList()
          }
        main.post {
          apps = list
          allowedPackages = allowed
        }
      },
      "wap-apps",
    ).start()
  }

  private fun appLabel(pm: PackageManager, info: PackageInfo): String {
    val ai = info.applicationInfo ?: return info.packageName
    return try {
      pm.getApplicationLabel(ai).toString()
    } catch (_: Throwable) {
      info.packageName
    }
  }

  private fun writeBool(key: String, value: Boolean) {
    remote()?.edit()?.putBoolean(key, value)?.apply()
  }

  private fun writeInt(key: String, value: Int) {
    remote()?.edit()?.putInt(key, value)?.apply()
  }

  private fun writeString(key: String, value: String) {
    remote()?.edit()?.putString(key, value)?.apply()
  }

  fun setHookEnabled(v: Boolean) {
    writeBool("enabled", v)
    settings = settings.copy(hookEnabled = v)
  }

  fun setLogMax(v: Int) {
    writeInt(Settings.KEY_LOG_MAX, v)
    settings = settings.copy(logMax = v)
  }

  fun setLogChars(v: Int) {
    writeInt(Settings.KEY_LOG_CHARS, v)
    settings = settings.copy(logChars = v)
  }

  fun setBridgeTtl(v: Int) {
    writeInt(Bridge.KEY_TTL, v)
    settings = settings.copy(bridgeTtl = v)
  }

  fun setBridgeRate(v: Int) {
    writeInt(Settings.KEY_BRIDGE_RATE, v)
    settings = settings.copy(bridgeRate = v)
  }

  fun setContactLimit(v: Int) {
    writeInt(Settings.KEY_CONTACT_LIMIT, v)
    settings = settings.copy(contactLimit = v)
  }

  fun setReadLimit(v: Int) {
    writeInt(Settings.KEY_READ_LIMIT, v)
    settings = settings.copy(readLimit = v)
  }

  fun setCacheMinutes(v: Int) {
    writeInt(Settings.KEY_CACHE_MINUTES, v)
    settings = settings.copy(cacheMinutes = v)
  }

  fun setQueryTimeout(v: Int) {
    writeInt(Settings.KEY_QUERY_TIMEOUT, v)
    settings = settings.copy(queryTimeout = v)
  }

  fun setReadyTtl(v: Int) {
    writeInt(Settings.KEY_READY_TTL, v)
    settings = settings.copy(readyTtl = v)
  }

  fun setWarmup(v: Int) {
    writeInt(Settings.KEY_WARMUP, v)
    settings = settings.copy(warmup = v)
  }

  fun setAutoLaunch(v: Boolean) {
    writeBool(Settings.KEY_AUTO_LAUNCH, v)
    settings = settings.copy(autoLaunch = v)
  }

  fun setAllowShell(v: Boolean) {
    writeBool(Settings.KEY_ALLOW_SHELL, v)
    settings = settings.copy(allowShell = v)
  }

  fun updateDynamicColors(v: Boolean) {
    dynamicColors = v
    uiPrefs.edit().putBoolean("dynamic", v).apply()
  }

  fun updateThemeMode(mode: ThemeMode) {
    themeMode = mode
    uiPrefs.edit().putString("theme_mode", mode.key).apply()
  }

  fun setBroadcastEnabled(v: Boolean) {
    writeBool(AutoSend.KEY_BROADCAST_ENABLED, v)
    autoSend = autoSend.copy(broadcastEnabled = v)
  }

  fun setBroadcastHandlers(v: String) {
    writeString(AutoSend.KEY_BROADCAST_HANDLERS, v)
    autoSend = autoSend.copy(broadcastHandlers = v)
  }

  fun setMaxLen(v: Int) {
    writeInt(AutoSend.KEY_MAX_LEN, v)
    autoSend = autoSend.copy(maxLen = v)
  }

  fun setSession(id: String) {
    writeString(Bridge.KEY_SESSION, id)
    selectedSession = id
  }

  fun updateFeaturesDefault(v: Boolean) {
    writeBool(Features.KEY_DEFAULT, v)
    featuresDefault = v
  }

  fun setFeatureEnabled(name: String, on: Boolean) {
    val next = enabledFeatures.toMutableSet()
    if (on) next.add(name) else next.remove(name)
    enabledFeatures = next
    writeString(Features.KEY_ENABLED, Features.encodeNames(next))
  }

  fun setAllFeatures(on: Boolean) {
    val next = if (on) features.map { it.name }.toSet() else emptySet<String>()
    enabledFeatures = next
    writeString(Features.KEY_ENABLED, Features.encodeNames(next))
  }

  fun setAppAllowed(pkg: String, allowed: Boolean) {
    val next = allowedPackages.toMutableSet()
    if (allowed) next.add(pkg) else next.remove(pkg)
    allowedPackages = next
    writeString(Bridge.KEY_ALLOWED, Features.encodeNames(next))
    apps =
      apps.map {
        if (it.packageName == pkg) it.copy(allowed = allowed) else it
      }
  }

  fun testSend() {
    val remote = remote()
    if (remote == null) {
      notify("Module inactive")
      return
    }
    val local = context.getSharedPreferences(Bridge.PREFS, Context.MODE_PRIVATE)
    Thread(
      {
        val self = Bridge.selfJid(context, remote)
        val jid = self.getString(Bridge.EXTRA_JID)
        if (jid == null || jid.isEmpty()) {
          val err =
            self.getString(Bridge.EXTRA_ERROR) ?: "Couldn't resolve account JID"
          main.post { notify(err) }
          return@Thread
        }
        val result =
          Bridge.send(
            context,
            remote,
            local,
            null,
            "WAP auto-send test",
            null,
            null,
            jid,
            null,
            null,
            false,
          )
        val err = result.getString(Bridge.EXTRA_ERROR)
        main.post { notify(err ?: "Sent") }
      },
      "wap-test-send",
    ).start()
  }

  // ---- StatusScreen ----

  fun refreshStatus() {
    mapping = parseMapping(mappingStatus())
    val remote = remote() ?: return
    Thread(
      {
        val res = Bridge.status(context.applicationContext, remote)
        val json = res.getString(Bridge.EXTRA_STATUS)
        val err = res.getString(Bridge.EXTRA_ERROR)
        main.post {
          if (json != null) {
            statusChecks = parseChecks(json)
          } else {
            addLog("status: ${err ?: "no reply"}", 2)
          }
        }
      },
      "wap-status",
    ).start()
  }

  private fun parseMapping(json: String): MappingStatus? =
    try {
      val o = JSONObject(json)
      MappingStatus(
        o.optString("version"),
        o.optString("mapping"),
        o.optBoolean("exact"),
        o.optString("featureFlag"),
        o.optBoolean("featureFlagDynamic"),
        o.optString("defaultSmali"),
      )
    } catch (_: Exception) {
      null
    }

  private fun parseChecks(json: String): List<StatusCheck> =
    try {
      val arr = JSONArray(json)
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          add(
            StatusCheck(
              o.optString("name"),
              o.optBoolean("found"),
              o.optString("detail"),
            ),
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }

  fun selectTestSession(id: String) {
    testSession = id
  }

  fun updateTestQuery(query: String) {
    testQuery = query
    contactResults = emptyList()
  }

  // all tests go through the content provider, the same path as `content call`
  private fun call(method: String, extras: Bundle): Bundle =
    try {
      context.contentResolver.call(
        Uri.parse("content://${Bridge.AUTHORITY}"),
        method,
        null,
        extras,
      ) ?: Bundle()
    } catch (t: Throwable) {
      Bundle().apply {
        putString(Bridge.EXTRA_ERROR, "${t.javaClass.simpleName}: ${t.message}")
      }
    }

  private fun queryExtras(): Bundle =
    Bundle().apply {
      putString("name", testQuery)
      putInt("limit", 5)
      putString("session", testSession)
    }

  // reactions and add-ons are not real chat messages, so they cannot be quoted
  private fun lastMessageId(json: String): String? {
    val arr = JSONArray(json)
    for (i in arr.length() - 1 downTo 0) {
      val o = arr.getJSONObject(i)
      if (o.optString("type") == "reaction") continue
      val id = o.optString("id")
      if (id.isNotEmpty()) return id
    }
    return null
  }

  // tests only run against the contact the user explicitly searched for
  private fun runTest(label: String, block: (ContactResult) -> String) {
    val target = contactResults.firstOrNull()
    if (target == null) {
      testResult = "$label: search for a contact first"
      return
    }
    testResult = "$label: running…"
    Thread(
      {
        val out =
          try {
            block(target)
          } catch (t: Throwable) {
            "${t.javaClass.simpleName}: ${t.message}"
          }
        main.post { testResult = "$label: $out" }
      },
      "wap-test-$label",
    ).start()
  }

  fun testSendSelf() =
    runTest("send") { target ->
      val res =
        call(
          "send",
          Bundle().apply {
            putString("token", target.token)
            putString("text", "WAP test")
            putString("session", testSession)
          },
        )
      res.getString(Bridge.EXTRA_ERROR) ?: "sent to ${target.name}"
    }

  fun testReadSelf() =
    runTest("read") { target ->
      val res =
        call(
          "read",
          Bundle().apply {
            putString("token", target.token)
            putInt("limit", 10)
            putString("session", testSession)
          },
        )
      val err = res.getString(Bridge.EXTRA_ERROR)
      if (err != null) {
        err
      } else {
        val json = res.getString(Bridge.EXTRA_MESSAGES) ?: return@runTest "empty"
        "${JSONArray(json).length()} messages from ${target.name}"
      }
    }

  fun testReactSelf() =
    runTest("react") { target ->
      val read =
        call(
          "read",
          Bundle().apply {
            putString("token", target.token)
            putInt("limit", 10)
            putString("session", testSession)
          },
        )
      val err = read.getString(Bridge.EXTRA_ERROR)
      if (err != null) {
        err
      } else {
        val json = read.getString(Bridge.EXTRA_MESSAGES) ?: return@runTest "empty"
        val id =
          lastMessageId(json) ?: return@runTest "no messages from ${target.name}"
        val res =
          call(
            "react",
            Bundle().apply {
              putString("token", target.token)
              putString("id", id)
              putString("emoji", "👍")
              putString("session", testSession)
            },
          )
        res.getString(Bridge.EXTRA_ERROR) ?: "reacted to $id in ${target.name}"
      }
    }

  fun testReplySelf() =
    runTest("reply") { target ->
      val read =
        call(
          "read",
          Bundle().apply {
            putString("token", target.token)
            putInt("limit", 10)
            putString("session", testSession)
          },
        )
      val err = read.getString(Bridge.EXTRA_ERROR)
      if (err != null) {
        err
      } else {
        val json = read.getString(Bridge.EXTRA_MESSAGES) ?: return@runTest "empty"
        val id =
          lastMessageId(json) ?: return@runTest "no messages from ${target.name}"
        val res =
          call(
            "send",
            Bundle().apply {
              putString("token", target.token)
              putString("text", "WAP reply")
              putString("reply_to", id)
              putString("session", testSession)
            },
          )
        res.getString(Bridge.EXTRA_ERROR) ?: "replied to $id in ${target.name}"
      }
    }

  fun testContactQuery() {
    if (testQuery.isBlank()) {
      notify("Enter a name to search")
      return
    }
    Thread(
      {
        val res = call("query_contacts", queryExtras())
        val err = res.getString(Bridge.EXTRA_ERROR)
        val json = res.getString(Bridge.EXTRA_JSON)
        main.post {
          if (json != null) {
            contactResults = parseContacts(json)
          } else {
            contactResults = emptyList()
            notify(err ?: "query failed")
          }
        }
      },
      "wap-contact-query",
    ).start()
  }

  private fun parseContacts(json: String): List<ContactResult> =
    try {
      val arr = JSONArray(json)
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          add(
            ContactResult(
              o.optString("name"),
              o.optString("token"),
              o.optBoolean("is_group"),
              o.optBoolean("is_business"),
              o.optBoolean("has_chat"),
            ),
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }

  fun openLsposed() {
    addLog("Opening LSPosed, needs root", 0)
    Thread(
      {
        val action =
          if (Build.VERSION.SDK_INT >= 29) {
            "android.telephony.action.SECRET_CODE"
          } else {
            "android.provider.Telephony.SECRET_CODE"
          }
        val cmd =
          "am broadcast -a $action -d android_secret_code://$LSPOSED_CODE android"
        try {
          val proc =
            ProcessBuilder("su", "-c", cmd)
              .redirectErrorStream(true)
              .start()
          if (!proc.waitFor(15, TimeUnit.SECONDS)) {
            proc.destroy()
            main.post { addLog("Not working: su timed out", 2) }
            return@Thread
          }
          val code = proc.exitValue()
          main.post {
            addLog(
              if (code == 0) {
                "LSPosed broadcast sent"
              } else {
                "Not working: su exited with $code"
              },
              if (code == 0) 1 else 2,
            )
          }
        } catch (_: Exception) {
          main.post {
            addLog(
              "Not working: no root, open LSPosed from the dialer code",
              2,
            )
          }
        }
      },
      "wap-lsposed",
    ).start()
  }

  fun forceStopWhatsApp() {
    Thread(
      {
        val stopped =
          try {
            val p =
              ProcessBuilder("su", "-c", "am force-stop $WHATSAPP")
                .redirectErrorStream(true)
                .start()
            if (p.waitFor(5, TimeUnit.SECONDS)) {
              p.exitValue() == 0
            } else {
              p.destroy()
              false
            }
          } catch (_: Throwable) {
            false
          }
        main.post {
          notify(
            if (stopped) {
              "WhatsApp force-stopped"
            } else {
              "Couldn't force-stop WhatsApp"
            },
          )
        }
      },
      "wap-force-stop",
    ).start()
  }

  fun openAppInfo() {
    val i =
      Intent(
        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:$WHATSAPP"),
      )
    try {
      context.startActivity(i)
    } catch (_: Exception) {
      notify("Couldn't open app info")
    }
  }

  fun requestOverlayPermission() {
    val i =
      Intent(
        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}"),
      )
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
      context.startActivity(i)
    } catch (_: Exception) {
      notify("Could not open settings")
    }
  }

  fun openWhatsApp() {
    val i = context.packageManager.getLaunchIntentForPackage(WHATSAPP)
    if (i == null) {
      notify("WhatsApp not installed")
      return
    }
    try {
      context.startActivity(i)
    } catch (_: Exception) {
      notify("WhatsApp not installed")
    }
  }

  private fun checkRoot() {
    Thread(
      {
        val root =
          try {
            val p =
              ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()
            if (p.waitFor(5, TimeUnit.SECONDS)) {
              p.exitValue() == 0
            } else {
              p.destroy()
              false
            }
          } catch (_: Throwable) {
            false
          }
        main.post { rootAvailable = root }
      },
      "wap-root",
    ).start()
  }

  private fun mergeFeatures(incoming: String?) {
    val s = service
    if (incoming == null || s == null) {
      addLog(
        "Not working: features reported but module inactive, not saved",
        2,
      )
      return
    }
    val p = s.getRemotePreferences(GROUP)
    val known =
      Features.parseDiscovered(
        p.getString(Features.KEY_DISCOVERED, ""),
      )
    val on =
      Features
        .parseNames(
          p.getString(Features.KEY_ENABLED, Features.DEF_ENABLED),
        ).toMutableSet()
    val byDefault = p.getBoolean(Features.KEY_DEFAULT, false)

    var added = 0
    for (e in Features.parseDiscovered(incoming).values) {
      if (!known.containsKey(e.name)) {
        added++
        if (byDefault) on.add(e.name)
      }
      known[e.name] = e
    }

    p
      .edit()
      .putString(Features.KEY_DISCOVERED, Features.encodeDiscovered(known.values))
      .putString(Features.KEY_ENABLED, Features.encodeNames(on))
      .apply()
    addLog("features: ${known.size} discovered, $added new", 1)
    loadFeatures()
  }
}
