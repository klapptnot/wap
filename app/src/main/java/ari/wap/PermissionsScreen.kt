package ari.wap

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
        start = Dimens.ScreenPadding,
        top = Dimens.ScreenPadding,
        end = Dimens.ScreenPadding,
        bottom = Dimens.ScreenBottomInset,
      ),
    verticalArrangement = Arrangement.spacedBy(Dimens.GroupSpacing),
  ) {
    item {
      Box(Modifier.padding(bottom = Dimens.ItemSpacing - Dimens.GroupSpacing)) {
        InfoCard(
          "Bridge callers",
          "Only apps enabled here can call the bridge. Root and adb shell are controlled by the setting.",
        )
      }
    }
    item {
      TextFieldRow(
        "Filter apps",
        query,
        { query = it },
        modifier =
          Modifier.padding(
            bottom =
              Dimens.ItemSpacing - Dimens.GroupSpacing,
          ),
      )
    }
    if (filtered.isEmpty()) {
      item {
        InfoCard(
          "No apps",
          if (controller.apps.isEmpty()) {
            "Loading apps…"
          } else {
            "No apps match the filter."
          },
        )
      }
    } else {
      itemsIndexed(
        filtered,
        key = { _, app -> app.packageName },
      ) { index, app ->
        WapCard(
          shape = groupShape(index, filtered.size),
          verticalPadding = Dimens.CardCompactVerticalPadding,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            PackageIcon(app.packageName)
            Spacer(Modifier.width(Dimens.ItemSpacing))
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

@Composable
private fun PackageIcon(
  pkg: String,
  size: Dp = Dimens.IconSizeLarge,
  modifier: Modifier = Modifier,
) {
  val pm = LocalContext.current.packageManager
  val bitmap by produceState<ImageBitmap?>(null, pkg) {
    value =
      withContext(Dispatchers.IO) {
        runCatching {
          pm
            .getApplicationIcon(pkg)
            .toBitmap(128, 128)
            .asImageBitmap()
        }.getOrNull()
      }
  }
  val b = bitmap
  if (b != null) {
    Image(
      bitmap = b,
      contentDescription = null,
      modifier = modifier.size(size),
    )
  } else {
    Spacer(modifier.size(size))
  }
}
