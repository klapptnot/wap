package ari.wap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun PermissionsScreen(controller: WapController) {
  var query by rememberSaveable { mutableStateOf("") }
  val filtered =
    remember(controller.apps, query) {
      if (query.isBlank()) {
        controller.apps
      } else {
        controller.apps.filter {
          it.label.contains(query, ignoreCase = true) ||
            it.packageName.contains(query, ignoreCase = true)
        }
      }
    }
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
      WapCard {
        Text(
          "Only apps enabled here can call the bridge. Root and adb shell are controlled by the setting.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    item {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Filter apps") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    if (filtered.isEmpty()) {
      item {
        WapCard {
          Text(
            if (controller.apps.isEmpty()) {
              "Loading apps…"
            } else {
              "No apps match the filter."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(filtered, key = { it.packageName }) { app ->
        WapCard(verticalPadding = 7.5.dp) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(
                app.label,
                style = MaterialTheme.typography.bodyLarge,
              )
              Text(
                app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = app.allowed,
              onCheckedChange = {
                controller.setAppAllowed(app.packageName, it)
              },
            )
          }
        }
      }
    }
  }
}
