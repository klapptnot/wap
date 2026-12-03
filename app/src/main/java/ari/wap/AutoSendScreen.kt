package ari.wap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AutoSendScreen(controller: WapController, onOpenApi: () -> Unit) {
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
    item {
      RowGroup {
        row { shape ->
          SwitchCard(
            "Enable auto-send",
            "Bypass verification for whitelisted sends",
            controller.autoSend.enabled,
            shape = shape,
          ) { controller.setAutoSendEnabled(it) }
        }
        row { shape ->
          SwitchCard(
            "Allow groups",
            "Permit @g.us JIDs in the whitelist",
            controller.autoSend.allowGroups,
            shape = shape,
          ) { controller.setAllowGroups(it) }
        }
        row { shape ->
          SwitchCard(
            "Broadcast messages",
            "Send incoming messages to the handlers below",
            controller.autoSend.broadcastEnabled,
            shape = shape,
          ) { controller.setBroadcastEnabled(it) }
        }
      }
    }
    item {
      WapCard {
        TextFieldRow(
          "Broadcast handlers",
          controller.autoSend.broadcastHandlers,
          { controller.setBroadcastHandlers(it) },
          placeholder = "com.example/.Receiver, one per line",
          singleLine = false,
          minLines = 4,
        )
      }
    }
    item {
      WapCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = controller.autoSend.token,
            onValueChange = { controller.setToken(it) },
            label = { Text("Master token") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          Spacer(Modifier.width(8.dp))
          OutlinedButton(onClick = { controller.generateToken() }) {
            Text("Generate")
          }
        }
      }
    }
    item {
      WapCard {
        TextFieldRow(
          "JIDs",
          controller.autoSend.jids,
          { controller.setJids(it) },
          placeholder = "One per line",
          singleLine = false,
          minLines = 4,
        )
      }
    }
    item {
      WapCard {
        SliderRow(
          "Max text length",
          "Longer messages are rejected",
          controller.autoSend.maxLen,
          100..8192,
          " chars",
        ) { controller.setMaxLen(it) }
      }
    }
    item {
      WapCard {
        Text("WhatsApp account", style = MaterialTheme.typography.bodyLarge)
        Text(
          "Choose which account the API uses",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        SessionDropdown(controller)
      }
    }
    item {
      WapCard(verticalPadding = 7.5.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
    item {
      WapCard {
        Text(
          "Bridge access",
          style = MaterialTheme.typography.titleSmallEmphasized,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          "${controller.allowedPackages.size} apps allowed · root/shell " +
            (if (controller.settings.allowShell) "allowed" else "blocked"),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          "Tokens are short-lived and resolve to a JID.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
        modifier = Modifier.width(20.dp).height(20.dp),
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
