package ari.wap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
fun AutoSendScreen(controller: WapController, onOpenApi: () -> Unit) {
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
    item { SectionTitle("Send") }
    item {
      RowGroup {
        row { shape ->
          SliderCard(
            "Max text length",
            "Longer messages are rejected",
            controller.autoSend.maxLen,
            100..8192,
            unit = " chars",
            shape = shape,
          ) { controller.setMaxLen(it) }
        }
        row { shape ->
          FieldCard(
            "Test JID",
            "JID used by the Test send button",
            shape,
          ) {
            TextFieldRow(
              "",
              controller.autoSend.jids,
              { controller.setJids(it) },
              placeholder = "JID",
              singleLine = false,
              minLines = 4,
            )
          }
        }
      }
    }

    item { SectionTitle("Broadcast") }
    item {
      RowGroup {
        row { shape ->
          SwitchCard(
            "Broadcast messages",
            "Send incoming messages to the handlers below",
            controller.autoSend.broadcastEnabled,
            shape = shape,
          ) { controller.setBroadcastEnabled(it) }
        }
        row { shape ->
          FieldCard(
            "Broadcast handlers",
            "Receivers that get incoming messages, one per line",
            shape,
          ) {
            TextFieldRow(
              "",
              controller.autoSend.broadcastHandlers,
              { controller.setBroadcastHandlers(it) },
              placeholder = "com.example/.Receiver",
              singleLine = false,
              minLines = 4,
            )
          }
        }
      }
    }

    item { SectionTitle("Bridge") }
    item {
      RowGroup {
        row { shape ->
          FieldCard(
            "WhatsApp account",
            "Choose which account the API uses",
            shape,
          ) {
            SessionDropdown(controller)
          }
        }
        row { shape ->
          InfoCard(
            "Bridge access",
            "${controller.allowedPackages.size} apps allowed · root/shell " +
              (if (controller.settings.allowShell) "allowed" else "blocked") +
              ". Tokens are short-lived and resolve to a JID.",
            shape,
          )
        }
        row { shape ->
          InfoCard(
            "Background launch",
            "Grant Display over other apps so WAP can start WhatsApp from the background",
            shape,
          )
        }
        row { shape ->
          ButtonsCard(shape) {
            OutlinedButton(
              onClick = { controller.requestOverlayPermission() },
              modifier = Modifier.weight(1f),
            ) { Text("Allow background launch") }
          }
        }
      }
    }

    item { SectionTitle("Try it") }
    item {
      RowGroup {
        row { shape ->
          ButtonsCard(shape) {
            Button(
              onClick = { controller.testSend() },
              modifier = Modifier.weight(1f),
            ) { Text("Test send") }
            OutlinedButton(
              onClick = onOpenApi,
              modifier = Modifier.weight(1f),
            ) { Text("API reference") }
          }
        }
      }
    }
  }
}

@Composable
private fun SessionDropdown(controller: WapController) {
  var expanded by remember { mutableStateOf(false) }
  val selected =
    controller.sessions.firstOrNull {
      it.id == controller.selectedSession
    }
  Box {
    OutlinedButton(
      onClick = { expanded = true },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        selected?.label ?: "Most recent",
        modifier = Modifier.weight(1f),
      )
      AppIcon(
        icon = { ctx, tint -> AppIcons.chevronRight(ctx, tint) },
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(Dimens.SpinnerSize),
      )
    }
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      DropdownMenuItem(
        text = { Text("Most recent") },
        onClick = {
          controller.setSession("")
          expanded = false
        },
      )
      controller.sessions.forEach { session ->
        DropdownMenuItem(
          text = { Text(session.label) },
          onClick = {
            controller.setSession(session.id)
            expanded = false
          },
        )
      }
    }
  }
}
