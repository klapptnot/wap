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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleSmallEmphasized,
    color = MaterialTheme.colorScheme.primary,
    modifier = modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp),
  )
}

@Composable
fun WapCard(
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(10.dp),
  verticalPadding: Dp = 16.dp,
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
        Modifier.padding(horizontal = 16.dp, vertical = verticalPadding),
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
        Modifier.padding(horizontal = 16.dp, vertical = verticalPadding),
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
    Spacer(Modifier.width(12.dp))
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
  shape: Shape = RoundedCornerShape(10.dp),
  onCheckedChange: (Boolean) -> Unit,
) {
  WapCard(shape = shape, verticalPadding = 7.5.dp) {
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
  var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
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
        "${local.roundToInt()}$unit",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Slider(
      value = local,
      onValueChange = { local = it },
      onValueChangeFinished = { onValueChange(local.roundToInt()) },
      valueRange = range.first.toFloat()..range.last.toFloat(),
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
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(title) },
    placeholder = { if (placeholder.isNotEmpty()) Text(placeholder) },
    singleLine = singleLine,
    minLines = minLines,
    modifier = modifier.fillMaxWidth(),
  )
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
      TextButton(onClick = {
        val cm =
          context.getSystemService(
            Context.CLIPBOARD_SERVICE,
          ) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(title, code))
      }) {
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
      modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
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
      modifier = Modifier.padding(top = 2.dp),
    )
  }
}

@Composable
fun NavCard(
  title: String,
  subtitle: String,
  shape: Shape = RoundedCornerShape(10.dp),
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
        modifier = Modifier.size(24.dp),
      )
    }
  }
}

@Composable
fun StatusCard(active: Boolean, onOpenLsposed: () -> Unit) {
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
  WapCard(onClick = if (active) null else onOpenLsposed) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      AppIcon(
        icon = icon,
        tint = color,
        modifier = Modifier.size(28.dp),
      )
      Spacer(Modifier.width(12.dp))
      Column(Modifier.weight(1f)) {
        Text(
          if (active) "Module is active" else "Module is disabled",
          style = MaterialTheme.typography.titleMediumEmphasized,
          color = color,
        )
        Text(
          if (active) {
            "Connected to LSPosed"
          } else {
            "Tap to open LSPosed and enable it"
          },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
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
  spacing: Dp = 2.dp,
  outerRadius: Dp = 24.dp,
  innerRadius: Dp = 10.dp,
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
      scope.rows[index](rowShape(index, count, outerRadius, innerRadius))
    }
  }
}

private fun rowShape(index: Int, count: Int, outer: Dp, inner: Dp): Shape {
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
