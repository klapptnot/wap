package ari.wap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@Composable
fun FeaturesScreen(controller: WapController) {
  var query by rememberSaveable { mutableStateOf("") }
  val filtered =
    remember(controller.features, query) {
      if (query.isBlank()) {
        controller.features
      } else {
        controller.features.filter { it.name.contains(query, ignoreCase = true) }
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
      SwitchCard(
        "Enable by default",
        "New features start enabled",
        controller.featuresDefault,
      ) { controller.updateFeaturesDefault(it) }
    }
    item {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Filter features") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    item {
      WapCard(verticalPadding = 7.5.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { controller.setAllFeatures(true) },
            modifier = Modifier.weight(1f),
          ) { Text("Enable all") }
          OutlinedButton(
            onClick = { controller.setAllFeatures(false) },
            modifier = Modifier.weight(1f),
          ) { Text("Disable all") }
        }
      }
    }
    if (filtered.isEmpty()) {
      item {
        WapCard {
          Text(
            if (controller.features.isEmpty()) {
              "No features discovered yet. They are reported on the hook's first call after WhatsApp starts."
            } else {
              "No features match the filter."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      item {
        RowGroup {
          filtered.forEach { entry ->
            row { shape ->
              WapCard(shape = shape, verticalPadding = 7.5.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Column(Modifier.weight(1f)) {
                    Text(
                      entry.name,
                      style =
                        MaterialTheme.typography.bodyLarge.copy(
                          fontFamily = FontFamily.Monospace,
                        ),
                    )
                    Text(
                      "index ${if (entry.index >= 0) entry.index else "?"} · persists launch: ${entry.persists}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Checkbox(
                    checked =
                      entry.name in controller.enabledFeatures,
                    onCheckedChange = {
                      controller.setFeatureEnabled(entry.name, it)
                    },
                  )
                }
              }
            }
          }
        }
      }
    }
    item {
      Text(
        "Changes apply after force-stopping WhatsApp",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(4.dp),
      )
    }
  }
}
