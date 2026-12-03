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
import androidx.compose.ui.platform.LocalContext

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
    if (dark && amoled) {
      base.copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceBright = Color.Black,
        surfaceContainer = Color.Black,
        surfaceContainerLow = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerHigh = Color.Black,
        surfaceContainerHighest = Color.Black,
      )
    } else {
      base
    }
  MaterialExpressiveTheme(
    colorScheme = scheme,
    motionScheme = MotionScheme.expressive(),
    content = content,
  )
}
