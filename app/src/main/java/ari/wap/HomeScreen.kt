package ari.wap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily

@Composable
fun HomeScreen(controller: WapController, onNavigate: (Route) -> Unit) {
  LaunchedEffect(Unit) { controller.refreshStatus() }
  val found = controller.statusChecks.count { it.found }
  val total = controller.statusChecks.size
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
    item {
      StatusCard(controller.active, found, total) {
        onNavigate(Route.Status)
      }
    }
    item {
      RowGroup {
        row { shape ->
          NavCard(
            "Features",
            "Choose which WhatsApp features are on",
            shape = shape,
          ) { onNavigate(Route.Features) }
        }
        row { shape ->
          NavCard(
            "Auto-send",
            "Whitelist-gated message content provider",
            shape = shape,
          ) { onNavigate(Route.AutoSend) }
        }
        row { shape ->
          NavCard(
            "Settings",
            "Bridge, appearance and logs",
            shape = shape,
          ) { onNavigate(Route.Settings) }
        }
        row { shape ->
          NavCard(
            "API permissions",
            "Apps allowed to use the bridge",
            shape = shape,
          ) { onNavigate(Route.Permissions) }
        }
      }
    }
    item {
      LogCard(controller)
    }
  }
}

@Composable
private fun LogCard(controller: WapController) {
  val listState = rememberLazyListState()
  LaunchedEffect(controller.logLines.size) {
    if (controller.logLines.isNotEmpty()) {
      listState.animateScrollToItem(controller.logLines.lastIndex)
    }
  }
  WapCard {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        "Log",
        style = MaterialTheme.typography.titleMediumEmphasized,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = { controller.clearLog() }) {
        Text("Clear")
      }
    }
    if (controller.logLines.isEmpty()) {
      Text(
        "log empty",
        style =
          MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
          ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().heightIn(max = Dimens.LogMaxHeight),
      ) {
        items(controller.logLines) { line ->
          Text(
            line.text,
            style =
              MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
              ),
            color =
              when (line.kind) {
                1 -> MaterialTheme.colorScheme.primary
                2 -> MaterialTheme.colorScheme.error
                3 -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.onSurface
              },
          )
        }
      }
    }
  }
}
