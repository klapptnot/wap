package ari.wap

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext

@Composable
fun AppIcon(
  icon: (Context, Int) -> Drawable,
  tint: Color,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val drawable = remember(tint) { icon(context, tint.toArgb()) }
  Canvas(modifier) {
    drawIntoCanvas { canvas ->
      drawable.setBounds(0, 0, size.width.toInt(), size.height.toInt())
      drawable.draw(canvas.nativeCanvas)
    }
  }
}
