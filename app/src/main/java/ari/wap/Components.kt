package ari.wap

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleSmallEmphasized,
    color = MaterialTheme.colorScheme.primary,
    modifier =
      modifier.padding(
        start = Dimens.XsPadding,
        top = Dimens.SectionTitleTop,
        bottom = Dimens.InlineSpacing,
      ),
  )
}

@Composable
fun WapCard(
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(Dimens.CardRadius),
  verticalPadding: Dp = Dimens.CardVerticalPadding,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors =
    CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
  if (onClick != null) {
    Card(
      onClick = onClick,
      modifier = modifier.fillMaxWidth(),
      shape = shape,
      colors = colors,
    ) {
      Column(
        Modifier.padding(
          horizontal = Dimens.CardHorizontalPadding,
          vertical = verticalPadding,
        ),
        content = content,
      )
    }
  } else {
    Card(
      modifier = modifier.fillMaxWidth(),
      shape = shape,
      colors = colors,
    ) {
      Column(
        Modifier.padding(
          horizontal = Dimens.CardHorizontalPadding,
          vertical = verticalPadding,
        ),
        content = content,
      )
    }
  }
}

@Composable
fun SwitchRow(
  title: String,
  subtitle: String? = null,
  checked: Boolean,
  enabled: Boolean = true,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(enabled = enabled) { onCheckedChange(!checked) },
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (subtitle != null) {
        Text(
          subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Spacer(Modifier.width(Dimens.ItemSpacing))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
    )
  }
}

@Composable
fun SwitchCard(
  title: String,
  subtitle: String? = null,
  checked: Boolean,
  enabled: Boolean = true,
  shape: Shape = RoundedCornerShape(Dimens.CardRadius),
  onCheckedChange: (Boolean) -> Unit,
) {
  WapCard(shape = shape, verticalPadding = Dimens.CardCompactVerticalPadding) {
    SwitchRow(
      title = title,
      subtitle = subtitle,
      checked = checked,
      enabled = enabled,
      onCheckedChange = onCheckedChange,
    )
  }
}

@Composable
fun SliderRow(
  title: String,
  subtitle: String? = null,
  value: Int,
  range: IntRange,
  unit: String = "",
  onValueChange: (Int) -> Unit,
) {
  val state =
    rememberSliderState(
      value = value.toFloat(),
      trackRange = range.first.toFloat()..range.last.toFloat(),
    )
  Column(Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (subtitle != null) {
          Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Text(
        "${state.value.roundToInt()}$unit",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Slider(
      state = state,
      onValueChange = { state.value = it },
      onValueChangeFinished = { onValueChange(state.value.roundToInt()) },
    )
  }
}

@Composable
fun TextFieldRow(
  title: String,
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String = "",
  singleLine: Boolean = true,
  minLines: Int = 1,
  modifier: Modifier = Modifier,
) {
  val labelSlot: (@Composable () -> Unit)? =
    if (title.isNotEmpty()) {
      { Text(title) }
    } else {
      null
    }
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = labelSlot,
    placeholder = { if (placeholder.isNotEmpty()) Text(placeholder) },
    singleLine = singleLine,
    minLines = minLines,
    shape = RoundedCornerShape(Dimens.FieldRadius),
    modifier = modifier.fillMaxWidth(),
  )
}

@Composable
fun SliderCard(
  title: String,
  subtitle: String,
  value: Int,
  range: IntRange,
  unit: String = "",
  shape: Shape = RoundedCornerShape(Dimens.CardRadius),
  onValueChange: (Int) -> Unit,
) {
  WapCard(shape = shape) {
    SliderRow(
      title = title,
      subtitle = subtitle,
      value = value,
      range = range,
      unit = unit,
      onValueChange = onValueChange,
    )
  }
}

// Card with a title, an explanation, and a control below them
@Composable
fun FieldCard(
  title: String,
  subtitle: String,
  shape: Shape = RoundedCornerShape(Dimens.CardRadius),
  content: @Composable ColumnScope.() -> Unit,
) {
  WapCard(shape = shape) {
    Text(
      title,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(Dimens.ItemSpacing))
    content()
  }
}

@Composable
fun ButtonsCard(
  shape: Shape = RoundedCornerShape(Dimens.CardRadius),
  content: @Composable RowScope.() -> Unit,
) {
  WapCard(shape = shape, verticalPadding = Dimens.CardCompactVerticalPadding) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(Dimens.InlineSpacing),
      content = content,
    )
  }
}

@Composable
fun InfoCard(
  title: String,
  text: String,
  shape: Shape = RoundedCornerShape(Dimens.CardRadius),
) {
  WapCard(shape = shape) {
    Text(
      title,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

// flags are dimmed, placeholders you must replace are highlighted
private val CommandToken =
  Regex("""--extra|--method|TOKEN|MESSAGE_ID|content://\.\.\.""")

@Composable
private fun styleCommand(code: String): AnnotatedString {
  val flag = MaterialTheme.colorScheme.outline
  val placeholder = MaterialTheme.colorScheme.tertiary
  return remember(code, flag, placeholder) {
    // one flag per line when displayed; the copied text stays a single line
    val pretty =
      code
        .replace(" --method ", " \\\n  --method ")
        .replace(" --extra ", " \\\n  --extra ")
    buildAnnotatedString {
      var last = 0
      for (m in CommandToken.findAll(pretty)) {
        append(pretty.substring(last, m.range.first))
        val color = if (m.value.startsWith("--")) flag else placeholder
        withStyle(SpanStyle(color = color)) { append(m.value) }
        last = m.range.last + 1
      }
      append(pretty.substring(last))
    }
  }
}

@Composable
fun CodeCard(title: String, code: String) {
  val context = LocalContext.current
  var copied by remember { mutableStateOf(false) }
  LaunchedEffect(copied) {
    if (copied) {
      delay(1500)
      copied = false
    }
  }
  WapCard(
    onClick = {
      val cm =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
      cm.setPrimaryClip(ClipData.newPlainText(title, code))
      copied = true
    },
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        title,
        style = MaterialTheme.typography.titleSmallEmphasized,
        modifier = Modifier.weight(1f),
      )
      Text(
        if (copied) "Copied" else "Tap to copy",
        style = MaterialTheme.typography.labelMedium,
        color =
          if (copied) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
      )
    }
    Text(
      styleCommand(code),
      style =
        MaterialTheme.typography.bodySmall.copy(
          fontFamily = FontFamily.Monospace,
        ),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.fillMaxWidth().padding(top = Dimens.InlineSpacing),
    )
  }
}

@Composable
fun NavCard(
  title: String,
  subtitle: String,
  shape: Shape = RoundedCornerShape(Dimens.CardRadius),
  onClick: () -> Unit,
) {
  WapCard(shape = shape, onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
          subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      AppIcon(
        icon = { ctx, tint -> AppIcons.chevronRight(ctx, tint) },
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(Dimens.IconSize),
      )
    }
  }
}

@Composable
fun MorphBadge(
  color: Color,
  modifier: Modifier = Modifier,
  diameter: Dp = Dimens.BadgeSize,
  content: @Composable BoxScope.() -> Unit,
) {
  val transition = rememberInfiniteTransition(label = "badge")
  val angle by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing)),
      label = "spin",
    )
  val depth by
    transition.animateFloat(
      initialValue = 0.04f,
      targetValue = 0.12f,
      animationSpec =
        infiniteRepeatable(
          tween(2800, easing = FastOutSlowInEasing),
          RepeatMode.Reverse,
        ),
      label = "morph",
    )
  Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
    Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = angle }) {
      drawPath(cookiePath(this.size, depth), color)
    }
    content()
  }
}

// radius r(a) = R * (1 + depth * cos(9a)): nine scallops, depth sets how deep
private fun cookiePath(size: Size, depth: Float): Path {
  val path = Path()
  val cx = size.width / 2f
  val cy = size.height / 2f
  val base = size.minDimension / 2f / (1f + depth)
  val steps = 240
  for (i in 0..steps) {
    val a = i.toFloat() / steps * 2f * PI.toFloat()
    val r = base * (1f + depth * cos(9f * a))
    val x = cx + r * cos(a)
    val y = cy + r * sin(a)
    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
  }
  path.close()
  return path
}

@Composable
fun StatusCard(active: Boolean, found: Int, total: Int, onOpen: () -> Unit) {
  val color =
    if (active) {
      MaterialTheme.colorScheme.primary
    } else {
      MaterialTheme.colorScheme.error
    }
  val icon: (Context, Int) -> Drawable =
    if (active) {
      { ctx, tint -> AppIcons.check(ctx, tint) }
    } else {
      { ctx, tint -> AppIcons.chevronRight(ctx, tint) }
    }
  val badge =
    if (active) {
      MaterialTheme.colorScheme.primaryContainer
    } else {
      MaterialTheme.colorScheme.errorContainer
    }
  val onBadge =
    if (active) {
      MaterialTheme.colorScheme.onPrimaryContainer
    } else {
      MaterialTheme.colorScheme.onErrorContainer
    }
  val pct = if (total > 0) found.toFloat() / total else 0f
  WapCard(onClick = onOpen) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      MorphBadge(badge) {
        AppIcon(
          icon = icon,
          tint = onBadge,
          modifier = Modifier.size(Dimens.IconSizeLarge),
        )
      }
      Spacer(Modifier.width(Dimens.ItemSpacing))
      Column(Modifier.weight(1f)) {
        Text(
          if (active) "Module is active" else "Module is disabled",
          style = MaterialTheme.typography.titleMediumEmphasized,
          color = color,
        )
        Text(
          if (total > 0) {
            "$found of $total methods found"
          } else {
            "Tap to see the status"
          },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        "${(pct * 100).toInt()}%",
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = color,
      )
    }
  }
}

class RowGroupScope {
  internal val rows = mutableListOf<@Composable (Shape) -> Unit>()

  fun row(content: @Composable (Shape) -> Unit) {
    rows.add(content)
  }
}

@Composable
fun RowGroup(
  modifier: Modifier = Modifier,
  spacing: Dp = Dimens.GroupSpacing,
  outerRadius: Dp = Dimens.GroupOuterRadius,
  innerRadius: Dp = Dimens.GroupInnerRadius,
  content: @Composable RowGroupScope.() -> Unit,
) {
  val scope = remember { RowGroupScope() }
  scope.rows.clear()
  scope.content()
  val count = scope.rows.size
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(spacing),
  ) {
    for (index in scope.rows.indices) {
      scope.rows[index](groupShape(index, count, outerRadius, innerRadius))
    }
  }
}

fun groupShape(
  index: Int,
  count: Int,
  outer: Dp = Dimens.GroupOuterRadius,
  inner: Dp = Dimens.GroupInnerRadius,
): Shape {
  if (count <= 1) return RoundedCornerShape(outer)
  val top = if (index == 0) outer else inner
  val bottom = if (index == count - 1) outer else inner
  return RoundedCornerShape(
    topStart = top,
    topEnd = top,
    bottomStart = bottom,
    bottomEnd = bottom,
  )
}
