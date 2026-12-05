package ari.wap

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun SettingsScreen(controller: WapController) {
  val canDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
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
    item { SectionTitle("Hook") }
    item {
      RowGroup {
        row { shape ->
          SwitchCard(
            "Hook enabled",
            "Turn the WhatsApp hook on or off",
            controller.settings.hookEnabled,
            shape = shape,
          ) { controller.setHookEnabled(it) }
        }
        row { shape ->
          FieldCard(
            "SMALI signature",
            "The method the hook attaches to. Apply saves it, Search finds it in the installed WhatsApp.",
            shape,
          ) {
            TextFieldRow(
              "",
              controller.settings.smali,
              { controller.setSmali(it) },
              placeholder = WapController.DEF_SMALI,
            )
            Spacer(Modifier.height(Dimens.InlineSpacing))
            Row(
              horizontalArrangement =
                Arrangement.spacedBy(
                  Dimens.InlineSpacing,
                ),
            ) {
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
      }
    }

    item { SectionTitle("Appearance") }
    item {
      RowGroup {
        row { shape ->
          FieldCard(
            "Theme",
            "Light, dark, AMOLED black, or follow the system",
            shape,
          ) {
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
          }
        }
        row { shape ->
          SwitchCard(
            "Dynamic color",
            if (canDynamic) {
              "Follow the system palette"
            } else {
              "Needs Android 12 or newer"
            },
            controller.dynamicColors && canDynamic,
            enabled = canDynamic,
            shape = shape,
          ) { controller.updateDynamicColors(it) }
        }
      }
    }

    item { SectionTitle("Log") }
    item {
      RowGroup {
        row { shape ->
          SliderCard(
            "Max log lines",
            "Older lines are dropped",
            controller.settings.logMax,
            10..500,
            shape = shape,
          ) { controller.setLogMax(it) }
        }
        row { shape ->
          SliderCard(
            "Max line length",
            "Longer lines are truncated",
            controller.settings.logChars,
            100..1000,
            unit = " chars",
            shape = shape,
          ) { controller.setLogChars(it) }
        }
      }
    }

    item { SectionTitle("Bridge") }
    item {
      RowGroup {
        row { shape ->
          SwitchCard(
            "Allow root/shell callers",
            "Let adb and root call the bridge",
            controller.settings.allowShell,
            shape = shape,
          ) { controller.setAllowShell(it) }
        }
        row { shape ->
          SliderCard(
            "Token TTL",
            "How long contact tokens stay valid",
            controller.settings.bridgeTtl,
            1..1440,
            unit = " min",
            shape = shape,
          ) { controller.setBridgeTtl(it) }
        }
        row { shape ->
          SliderCard(
            "Send rate limit",
            "Minimum gap between sends",
            controller.settings.bridgeRate,
            0..60,
            unit = " s",
            shape = shape,
          ) { controller.setBridgeRate(it) }
        }
        row { shape ->
          SliderCard(
            "Contact query limit",
            "Maximum contacts returned",
            controller.settings.contactLimit,
            10..200,
            shape = shape,
          ) { controller.setContactLimit(it) }
        }
        row { shape ->
          SliderCard(
            "Read message limit",
            "Default messages returned",
            controller.settings.readLimit,
            5..100,
            shape = shape,
          ) { controller.setReadLimit(it) }
        }
      }
    }

    item { SectionTitle("Timing") }
    item {
      RowGroup {
        row { shape ->
          SliderCard(
            "Contact cache",
            "How long contacts are cached",
            controller.settings.cacheMinutes,
            0..60,
            unit = " min",
            shape = shape,
          ) { controller.setCacheMinutes(it) }
        }
        row { shape ->
          SliderCard(
            "Query timeout",
            "How long to wait for the hook",
            controller.settings.queryTimeout,
            1..30,
            unit = " s",
            shape = shape,
          ) { controller.setQueryTimeout(it) }
        }
        row { shape ->
          SliderCard(
            "Ready TTL",
            "How long a ready hook is trusted",
            controller.settings.readyTtl,
            5..120,
            unit = " s",
            shape = shape,
          ) { controller.setReadyTtl(it) }
        }
        row { shape ->
          SliderCard(
            "Warm-up wait",
            "How long to wait for WhatsApp to start",
            controller.settings.warmup,
            1..15,
            unit = " s",
            shape = shape,
          ) { controller.setWarmup(it) }
        }
      }
    }

    item { SectionTitle("WhatsApp") }
    item {
      RowGroup {
        row { shape ->
          SwitchCard(
            "Launch WhatsApp automatically",
            "Start WhatsApp when the bridge needs it. Off means the bridge only uses an already-running WhatsApp.",
            controller.settings.autoLaunch,
            shape = shape,
          ) { controller.setAutoLaunch(it) }
        }
        row { shape ->
          FieldCard(
            "Restart WhatsApp",
            "Hook changes apply after WhatsApp is force-stopped and opened again",
            shape,
          ) {
            Row(
              horizontalArrangement =
                Arrangement.spacedBy(
                  Dimens.InlineSpacing,
                ),
            ) {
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
                    "Force stop"
                  } else {
                    "App info"
                  },
                )
              }
              OutlinedButton(
                onClick = { controller.openWhatsApp() },
                modifier = Modifier.weight(1f),
              ) { Text("Open") }
            }
          }
        }
      }
    }

    item { SectionTitle("About") }
    item {
      RowGroup {
        row { shape ->
          InfoCard(
            "WAP",
            "Xposed module for WhatsApp. UI built with Jetpack Compose Material 3 Expressive.",
            shape,
          )
        }
      }
    }
  }
}
