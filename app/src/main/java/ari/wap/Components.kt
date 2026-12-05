package ari.wap

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.drawable.Drawable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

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

@Composable
fun CodeCard(title: String, code: String) {
  val context = LocalContext.current
  WapCard {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        title,
        style = MaterialTheme.typography.titleSmallEmphasized,
        modifier = Modifier.weight(1f),
      )
      TextButton(
        onClick = {
          val cm =
            context.getSystemService(
              Context.CLIPBOARD_SERVICE,
            ) as ClipboardManager
          cm.setPrimaryClip(ClipData.newPlainText(title, code))
        },
      ) {
        Text("Copy")
      }
    }
    Text(
      code,
      style =
        MaterialTheme.typography.bodySmall.copy(
          fontFamily = FontFamily.Monospace,
        ),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.fillMaxWidth().padding(top = Dimens.XsPadding),
    )
  }
}

@Composable
fun DocCard(name: String, description: String) {
  WapCard {
    Text(
      name,
      style =
        MaterialTheme.typography.titleSmall.copy(
          fontFamily = FontFamily.Monospace,
        ),
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      description,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(top = Dimens.XxsPadding),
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
  val pct = if (total > 0) found.toFloat() / total else 0f
  WapCard(onClick = onOpen) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      AppIcon(
        icon = icon,
        tint = color,
        modifier = Modifier.size(Dimens.IconSizeLarge),
      )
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
