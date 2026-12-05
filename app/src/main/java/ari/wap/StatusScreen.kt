package ari.wap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily

@Composable
fun StatusScreen(controller: WapController) {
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
    item { SectionTitle("Module") }
    item { SummaryCard(controller, found, total) }
    item { SectionTitle("Tests") }
    item { TestCard(controller) }
    item { SectionTitle("Methods") }
    if (controller.statusChecks.isEmpty()) {
      item {
        InfoCard(
          "No data",
          "The hook has not reported yet. Force-stop WhatsApp and open it again.",
        )
      }
    } else {
      item {
        RowGroup {
          controller.statusChecks.forEach { check ->
            row { shape -> CheckRow(check, shape) }
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryCard(controller: WapController, found: Int, total: Int) {
  val pct = if (total > 0) found.toFloat() / total else 0f
  WapCard {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(
          if (controller.active) "Module is active" else "Module is disabled",
          style = MaterialTheme.typography.titleMediumEmphasized,
          color =
            if (controller.active) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.error
            },
        )
        Text(
          "$found of $total methods found",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        "${(pct * 100).toInt()}%",
        style = MaterialTheme.typography.titleLargeEmphasized,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Spacer(Modifier.height(Dimens.InlineSpacing))
    LinearProgressIndicator(
      progress = { pct },
      modifier = Modifier.fillMaxWidth(),
    )
    val m = controller.mapping
    if (m != null) {
      Spacer(Modifier.height(Dimens.InlineSpacing))
      Text(
        "WhatsApp ${m.version.ifEmpty { "?" }} · mapping ${m.mapping}" +
          (if (m.exact) "" else " (fallback)"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        "feature flag: " +
          (if (m.featureFlag.isNotEmpty()) m.featureFlag else m.defaultSmali) +
          (if (m.featureFlagDynamic) " (dynamic)" else ""),
        style =
          MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
          ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Spacer(Modifier.height(Dimens.InlineSpacing))
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.InlineSpacing)) {
      OutlinedButton(
        onClick = { controller.refreshStatus() },
        modifier = Modifier.weight(1f),
      ) { Text("Refresh") }
      if (!controller.active) {
        OutlinedButton(
          onClick = { controller.openLsposed() },
          modifier = Modifier.weight(1f),
        ) { Text("Open LSPosed") }
      }
    }
  }
}

@Composable
private fun TestCard(controller: WapController) {
  RowGroup {
    row { shape ->
      FieldCard(
        "Test session",
        "Only affects these tests, not the bridge",
        shape,
      ) {
        TestSessionDropdown(controller)
      }
    }
    row { shape ->
      FieldCard(
        "Target",
        "Search a name; the first result is the test target",
        shape,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.InlineSpacing)) {
          TextFieldRow(
            "",
            controller.testQuery,
            { controller.updateTestQuery(it) },
            placeholder = "Name prefix",
          )
          Button(
            onClick = { controller.testContactQuery() },
            modifier = Modifier.fillMaxWidth(),
          ) { Text("Query") }
          if (controller.contactResults.isNotEmpty()) {
            controller.contactResults.forEach { c -> ContactRow(c) }
          }
        }
      }
    }
    row { shape ->
      val target = controller.contactResults.firstOrNull()
      val enabled = target != null
      FieldCard(
        "Self tests",
        if (target != null) {
          "Target: ${target.name.ifEmpty { "(no name)" }}"
        } else {
          "Search for a contact above to enable the tests"
        },
        shape,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.InlineSpacing)) {
          Row(horizontalArrangement = Arrangement.spacedBy(Dimens.InlineSpacing)) {
            Button(
              onClick = { controller.testSendSelf() },
              enabled = enabled,
              modifier = Modifier.weight(1f),
            ) { Text("Send") }
            OutlinedButton(
              onClick = { controller.testReadSelf() },
              enabled = enabled,
              modifier = Modifier.weight(1f),
            ) { Text("Read") }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(Dimens.InlineSpacing)) {
            OutlinedButton(
              onClick = { controller.testReactSelf() },
              enabled = enabled,
              modifier = Modifier.weight(1f),
            ) { Text("React") }
            OutlinedButton(
              onClick = { controller.testReplySelf() },
              enabled = enabled,
              modifier = Modifier.weight(1f),
            ) { Text("Reply") }
          }
          if (controller.testResult.isNotEmpty()) {
            Text(
              controller.testResult,
              style =
                MaterialTheme.typography.bodySmall.copy(
                  fontFamily = FontFamily.Monospace,
                ),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ContactRow(c: ContactResult) {
  Column(Modifier.fillMaxWidth().padding(vertical = Dimens.XxsPadding)) {
    Text(
      c.name.ifEmpty { "(no name)" },
      style = MaterialTheme.typography.bodyLarge,
    )
    Text(
      c.token.take(12) + "…" +
        (if (c.group) " · group" else "") +
        (if (c.business) " · business" else "") +
        (if (c.hasChat) "" else " · no chat"),
      style =
        MaterialTheme.typography.bodySmall.copy(
          fontFamily = FontFamily.Monospace,
        ),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun TestSessionDropdown(controller: WapController) {
  var expanded by remember { mutableStateOf(false) }
  val selected =
    controller.sessions.firstOrNull { it.id == controller.testSession }
  Box {
    OutlinedButton(
      onClick = { expanded = true },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        selected?.label ?: "Most recent",
        modifier = Modifier.weight(1f),
      )
      AppIcon(
        icon = { ctx, tint -> AppIcons.chevronRight(ctx, tint) },
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(Dimens.SpinnerSize),
      )
    }
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      DropdownMenuItem(
        text = { Text("Most recent") },
        onClick = {
          controller.selectTestSession("")
          expanded = false
        },
      )
      controller.sessions.forEach { session ->
        DropdownMenuItem(
          text = { Text(session.label) },
          onClick = {
            controller.selectTestSession(session.id)
            expanded = false
          },
        )
      }
    }
  }
}

@Composable
private fun CheckRow(check: StatusCheck, shape: Shape) {
  WapCard(shape = shape, verticalPadding = Dimens.CardCompactVerticalPadding) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        if (check.found) "✓" else "✗",
        style = MaterialTheme.typography.titleMedium,
        color =
          if (check.found) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.error
          },
        modifier = Modifier.padding(end = Dimens.InlineSpacing),
      )
      Column(Modifier.weight(1f)) {
        Text(check.name, style = MaterialTheme.typography.bodyLarge)
        Text(
          check.detail,
          style =
            MaterialTheme.typography.bodySmall.copy(
              fontFamily = FontFamily.Monospace,
            ),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
