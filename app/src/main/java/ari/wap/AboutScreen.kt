package ari.wap

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val GITHUB = "https://github.com/klapptnot"
private const val SOURCE = "https://github.com/klapptnot/wap"
private const val MIT = "https://opensource.org/license/mit"

private class Dep(val name: String, val license: String, val url: String)

private val Deps =
  listOf(
    Dep(
      "Jetpack Compose",
      "Apache-2.0",
      "https://developer.android.com/jetpack/androidx/releases/compose",
    ),
    Dep(
      "AndroidX Activity Compose",
      "Apache-2.0",
      "https://developer.android.com/jetpack/androidx/releases/activity",
    ),
    Dep(
      "AndroidX Graphics Shapes",
      "Apache-2.0",
      "https://developer.android.com/jetpack/androidx/releases/graphics",
    ),
    Dep("Kotlin", "Apache-2.0", "https://github.com/JetBrains/kotlin"),
    Dep(
      "kotlinx.coroutines",
      "Apache-2.0",
      "https://github.com/Kotlin/kotlinx.coroutines",
    ),
    Dep("libxposed API", "Apache-2.0", "https://github.com/libxposed/api"),
    Dep(
      "libxposed service",
      "Apache-2.0",
      "https://github.com/libxposed/service",
    ),
  )

@Composable
fun AboutScreen() {
  val context = LocalContext.current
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
    item { Header(context) }

    item { SectionTitle("License") }
    item {
      RowGroup {
        row { shape ->
          InfoCard(
            "WAP is MIT licensed",
            "Free to use, copy, modify and share, with no limits. It comes " +
              "as is, without warranty, and the author takes no " +
              "responsibility for any damage.",
            shape,
          )
        }
        row { shape ->
          NavCard(
            "MIT license text",
            MIT.removePrefix("https://"),
            shape = shape,
          ) { openUrl(context, MIT) }
        }
      }
    }

    item { SectionTitle("Third-party licenses") }
    item {
      RowGroup {
        Deps.forEach { dep ->
          row { shape ->
            NavCard(
              dep.name,
              "${dep.license} · ${dep.url.removePrefix("https://")}",
              shape = shape,
            ) { openUrl(context, dep.url) }
          }
        }
      }
    }

    item { SectionTitle("AI disclosure") }
    item {
      RowGroup {
        row { shape ->
          InfoCard(
            "UI code",
            "Most of the UI is written by AI. DeepSeek v4.1 Flash 1017 wrote " +
              "the first version and the Compose port. Claude Sonnet 5.5 " +
              "(Anthropic) made it look right.",
            shape,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Header(context: Context) {
  val version =
    remember {
      runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "Version ${info.versionName} (${info.longVersionCode})"
      }.getOrDefault("")
    }
  Column(
    modifier = Modifier.fillMaxWidth().padding(top = Dimens.ScreenPadding),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier =
        Modifier
          .size(112.dp)
          .background(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialShapes.Cookie9Sided.toShape(),
          ),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        "W",
        style =
          MaterialTheme.typography.displayMedium.copy(
            fontWeight = FontWeight.Bold,
          ),
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
    Text(
      "WAP",
      style = MaterialTheme.typography.headlineMediumEmphasized,
      modifier = Modifier.padding(top = Dimens.ItemSpacing),
    )
    Text(
      "Xposed module for WhatsApp",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (version.isNotEmpty()) {
      Text(
        version,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(top = Dimens.XsPadding),
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = Dimens.ScreenPadding),
      horizontalArrangement = Arrangement.spacedBy(Dimens.InlineSpacing),
    ) {
      // expressive button shapes: the corners morph while the button is pressed
      Button(
        onClick = { openUrl(context, GITHUB) },
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.weight(1f),
      ) { Text("klapptnot") }
      OutlinedButton(
        onClick = { openUrl(context, SOURCE) },
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.weight(1f),
      ) { Text("Source") }
    }
  }
}

private fun openUrl(context: Context, url: String) {
  try {
    context.startActivity(
      Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
  } catch (_: ActivityNotFoundException) {
    // no browser installed, nothing to open
  }
}
