package ari.wap

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(controller: WapController) {
  val canDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        start = 16.dp,
        top = 16.dp,
        end = 16.dp,
        bottom = 128.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item { SectionTitle("Hook") }
    item {
      SwitchCard(
        "Hook enabled",
        "Turn the WhatsApp hook on or off",
        controller.settings.hookEnabled,
      ) { controller.setHookEnabled(it) }
    }
    item {
      WapCard {
        TextFieldRow(
          "SMALI signature",
          controller.settings.smali,
          { controller.setSmali(it) },
          placeholder = WapController.DEF_SMALI,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = {
              val err =
                controller.parseAndApply(
                  controller.settings.smali,
                )
              controller.notify(
                err ?: "Matches: force-stop WhatsApp to try",
              )
            },
            modifier = Modifier.weight(1f),
          ) { Text("Apply") }
          OutlinedButton(
            onClick = {
              controller.searchSmali { result ->
                when (result) {
                  is DexSearch.Found -> {
                    controller.setSmali(result.smali)
                    val err =
                      controller.parseAndApply(
                        result.smali,
                      )
                    controller.notify(
                      err
                        ?: "Matches: force-stop WhatsApp to try",
                    )
                  }

                  is DexSearch.Failed -> {
                    controller.notify(result.message)
                  }
                }
              }
            },
            modifier = Modifier.weight(1f),
          ) { Text("Search") }
        }
      }
    }
    item {
      WapCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Appearance", style = MaterialTheme.typography.titleMedium)

          SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { i, mode ->
              SegmentedButton(
                selected = controller.themeMode == mode,
                onClick = { controller.updateThemeMode(mode) },
                shape =
                  SegmentedButtonDefaults.itemShape(
                    i,
                    ThemeMode.entries.size,
                  ),
                icon = {},
              ) {
                Text(mode.label, maxLines = 1)
              }
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(
                "Dynamic color",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                if (canDynamic) {
                  "Follow the system palette"
                } else {
                  "Needs Android 12 or newer"
                },
                style = MaterialTheme.typography.bodyMedium,
              )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
              checked = controller.dynamicColors && canDynamic,
              onCheckedChange = { controller.updateDynamicColors(it) },
              enabled = canDynamic,
            )
          }
        }
      }
    }
    item { SectionTitle("Log") }
    item {
      WapCard {
        SliderRow(
          "Max log lines",
          "Older lines are dropped",
          controller.settings.logMax,
          10..500,
        ) { controller.setLogMax(it) }
      }
    }
    item {
      WapCard {
        SliderRow(
          "Max line length",
          "Longer lines are truncated",
          controller.settings.logChars,
          100..1000,
          " chars",
        ) { controller.setLogChars(it) }
      }
    }
    item { SectionTitle("Bridge") }
    item {
      WapCard {
        SliderRow(
          "Token TTL",
          "How long contact tokens stay valid",
          controller.settings.bridgeTtl,
          1..1440,
          " min",
        ) { controller.setBridgeTtl(it) }
      }
    }
    item {
      WapCard {
        SliderRow(
          "Send rate limit",
          "Minimum gap between sends",
          controller.settings.bridgeRate,
          0..60,
          " s",
        ) { controller.setBridgeRate(it) }
      }
    }
    item {
      WapCard {
        SliderRow(
          "Contact query limit",
          "Maximum contacts returned",
          controller.settings.contactLimit,
          10..200,
        ) { controller.setContactLimit(it) }
      }
    }
    item {
      WapCard {
        SliderRow(
          "Read message limit",
          "Default messages returned",
          controller.settings.readLimit,
          5..100,
        ) { controller.setReadLimit(it) }
      }
    }
    item {
      WapCard {
        SliderRow(
          "Contact cache",
          "How long contacts are cached",
          controller.settings.cacheMinutes,
          0..60,
          " min",
        ) { controller.setCacheMinutes(it) }
      }
    }
    item {
      WapCard {
        SliderRow(
          "Query timeout",
          "How long to wait for the hook",
          controller.settings.queryTimeout,
          1..30,
          " s",
        ) { controller.setQueryTimeout(it) }
      }
    }
    item {
      WapCard {
        SliderRow(
          "Ready TTL",
          "How long a ready hook is trusted",
          controller.settings.readyTtl,
          5..120,
          " s",
        ) { controller.setReadyTtl(it) }
      }
    }
    item {
      WapCard {
        SliderRow(
          "Warm-up wait",
          "How long to wait for WhatsApp to start",
          controller.settings.warmup,
          1..15,
          " s",
        ) { controller.setWarmup(it) }
      }
    }
    item {
      SwitchCard(
        "Allow root/shell callers",
        "Let adb and root call the bridge",
        controller.settings.allowShell,
      ) { controller.setAllowShell(it) }
    }
    item { SectionTitle("WhatsApp") }
    item {
      WapCard(verticalPadding = 7.5.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = {
              if (controller.rootAvailable) {
                controller.forceStopWhatsApp()
              } else {
                controller.openAppInfo()
              }
            },
            modifier = Modifier.weight(1f),
          ) {
            Text(
              if (controller.rootAvailable) {
                "Force stop WhatsApp"
              } else {
                "WhatsApp app info"
              },
            )
          }
          OutlinedButton(
            onClick = { controller.openWhatsApp() },
            modifier = Modifier.weight(1f),
          ) { Text("Open WhatsApp") }
        }
      }
    }
    item { SectionTitle("About") }
    item {
      WapCard {
        Text("WAP", style = MaterialTheme.typography.titleMediumEmphasized)
        Text(
          "Xposed module for WhatsApp. UI built with Jetpack Compose Material 3 Expressive.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
