package ari.wap

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val GITHUB = "https://github.com/klapptnot"
private const val AVATAR = "https://github.com/klapptnot.png?size=192"
private const val AVATAR_MAX_AGE_MS = 24L * 60 * 60 * 1000
private const val SOURCE = "https://github.com/klapptnot/wap"
private const val MIT = "https://opensource.org/license/mit"
private val AVATAR_SIZE = 40.dp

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
    item { Header() }

    item {
      RowGroup {
        row { shape ->
          LinkCard(
            "Developer",
            GITHUB.removePrefix("https://"),
            shape,
            leading = { DeveloperAvatar(context) },
          ) { openUrl(context, GITHUB) }
        }
        row { shape ->
          LinkCard(
            "Source code",
            SOURCE.removePrefix("https://"),
            shape,
            leading = {
              IconBubble {
                AppIcon(
                  icon = { ctx, tint -> AppIcons.code(ctx, tint) },
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(22.dp),
                )
              }
            },
          ) { openUrl(context, SOURCE) }
        }
      }
    }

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
          LinkCard(
            "MIT license text",
            MIT.removePrefix("https://"),
            shape,
          ) { openUrl(context, MIT) }
        }
      }
    }

    item { SectionTitle("Third-party licenses") }
    item {
      RowGroup {
        Deps.forEach { dep ->
          row { shape ->
            LinkCard(
              dep.name,
              "${dep.license} · ${dep.url.removePrefix("https://")}",
              shape,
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
private fun Header() {
  val context = LocalContext.current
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
  }
}

// a card that opens a web page, marked by the square-with-arrow icon
@Composable
private fun LinkCard(
  title: String,
  subtitle: String,
  shape: Shape,
  leading: (@Composable () -> Unit)? = null,
  onClick: () -> Unit,
) {
  WapCard(shape = shape, onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (leading != null) {
        leading()
        Spacer(Modifier.width(Dimens.ItemSpacing))
      }
      Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
          subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      AppIcon(
        icon = { ctx, tint -> AppIcons.openInNew(ctx, tint) },
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(Dimens.IconSize),
      )
    }
  }
}

@Composable
private fun IconBubble(content: @Composable () -> Unit) {
  Box(
    modifier =
      Modifier
        .size(AVATAR_SIZE)
        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
    contentAlignment = Alignment.Center,
  ) { content() }
}

@Composable
private fun DeveloperAvatar(context: Context) {
  val image = rememberAvatar(context)
  if (image != null) {
    Image(
      bitmap = image,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.size(AVATAR_SIZE).clip(CircleShape),
    )
  } else {
    // shown until the picture is cached, and when it cannot be fetched
    IconBubble {
      Text(
        "K",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
  }
}

// the cached picture shows at once, then a refresh runs if it is over a day old
@Composable
private fun rememberAvatar(context: Context): ImageBitmap? {
  var image by remember { mutableStateOf<ImageBitmap?>(null) }
  LaunchedEffect(Unit) {
    withContext(Dispatchers.IO) {
      AvatarCache.read(context)?.let { image = it.asImageBitmap() }
      if (AvatarCache.stale(context) && AvatarCache.download(context)) {
        AvatarCache.read(context)?.let { image = it.asImageBitmap() }
      }
    }
  }
  return image
}

private object AvatarCache {
  private fun file(context: Context) = File(context.cacheDir, "avatar.png")

  fun read(context: Context): Bitmap? {
    val f = file(context)
    return if (f.exists()) BitmapFactory.decodeFile(f.path) else null
  }

  fun stale(context: Context): Boolean {
    val f = file(context)
    return !f.exists() ||
      System.currentTimeMillis() - f.lastModified() > AVATAR_MAX_AGE_MS
  }

  // downloaded next to the cache first, so a failed fetch keeps the old file
  fun download(context: Context): Boolean {
    val tmp = File(context.cacheDir, "avatar.tmp")
    return try {
      val conn = URL(AVATAR).openConnection() as HttpURLConnection
      conn.connectTimeout = 8000
      conn.readTimeout = 8000
      conn.inputStream.use { input ->
        tmp.outputStream().use { input.copyTo(it) }
      }
      val valid = BitmapFactory.decodeFile(tmp.path) != null
      if (valid) tmp.renameTo(file(context)) else tmp.delete()
      valid
    } catch (_: Exception) {
      tmp.delete()
      false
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
