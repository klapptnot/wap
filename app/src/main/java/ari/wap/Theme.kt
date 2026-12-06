package ari.wap

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

private const val LIGHT_TINT = 0.08f
private const val DARK_TINT = 0.09f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WapTheme(
  themeMode: ThemeMode,
  dynamicColors: Boolean,
  content: @Composable () -> Unit,
) {
  val dark =
    when (themeMode) {
      ThemeMode.Light -> false
      ThemeMode.Dark, ThemeMode.Amoled -> true
      ThemeMode.System -> isSystemInDarkTheme()
    }
  val amoled = themeMode == ThemeMode.Amoled
  val context = LocalContext.current
  val base: ColorScheme =
    when {
      dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        if (dark) {
          dynamicDarkColorScheme(
            context,
          )
        } else {
          dynamicLightColorScheme(context)
        }
      }

      dark -> {
        darkColorScheme()
      }

      else -> {
        expressiveLightColorScheme()
      }
    }
  val scheme =
    when {
      dark && amoled -> base.amoled()
      dark -> base.tintedDark()
      else -> base.tintedLight()
    }
  MaterialExpressiveTheme(
    colorScheme = scheme,
    motionScheme = MotionScheme.expressive(),
    content = content,
  )
}

private fun ColorScheme.tintedLight(): ColorScheme {
  fun t(c: Color) = lerp(c, primary, LIGHT_TINT)
  return copy(
    background = t(surfaceContainer),
    surface = t(surfaceContainer),
    surfaceDim = t(surfaceDim),
    surfaceContainerLowest = surfaceContainerLowest,
    surfaceContainerLow = t(surfaceContainerLow),
    surfaceContainer = lerp(surfaceContainerLow, surfaceContainerLowest, 0.5f),
    surfaceContainerHigh = t(surfaceContainerHigh),
    surfaceContainerHighest = t(surfaceContainerHighest),
  )
}

private fun ColorScheme.tintedDark(): ColorScheme {
  fun t(c: Color) = lerp(c, primary, DARK_TINT)
  return copy(
    background = t(surfaceContainerLow),
    surface = t(surfaceContainerLow),
    surfaceDim = t(surface),
    surfaceBright = t(surfaceBright),
    surfaceContainerLowest = t(surface),
    surfaceContainerLow = t(surfaceContainer),
    surfaceContainer = t(surfaceContainerHigh),
    surfaceContainerHigh = t(surfaceContainerHighest),
    surfaceContainerHighest =
      lerp(
        surfaceContainerHighest,
        surfaceBright,
        0.5f,
      ),
  )
}

private fun ColorScheme.amoled(): ColorScheme =
  copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
  )
