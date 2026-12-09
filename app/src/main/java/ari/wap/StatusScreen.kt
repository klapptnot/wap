package ari.wap

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@Composable
fun StatusScreen(controller: WapController) {
  LaunchedEffect(Unit) { controller.refreshStatus() }
  val found = controller.statusChecks.count { it.found }
  val total = controller.statusChecks.size
  val missing = total - found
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
    item { SectionTitle("Self test") }
    item { TestCard(controller) }
    if (controller.testSteps.isNotEmpty()) {
      item { StepList(controller.testSteps) }
    }
    item {
      SectionTitle(
        if (missing >
          0
        ) {
          "Methods · $missing missing"
        } else {
          "Methods"
        },
      )
    }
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
          // missing methods first, they are the ones that need a look
          controller.statusChecks.sortedBy { it.found }.forEach { check ->
            row { shape -> CheckRow(check, shape) }
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryCard(controller: WapController, found: Int, total: Int) {
  val context = LocalContext.current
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
          (if (m.exact) "" else " (no table)"),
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
      OutlinedButton(
        onClick = { copyReport(context, buildReport(controller)) },
        modifier = Modifier.weight(1f),
      ) { Text("Copy report") }
    }
    Spacer(Modifier.height(Dimens.InlineSpacing))
    OutlinedButton(
      onClick = { controller.rescan() },
      modifier = Modifier.fillMaxWidth(),
    ) { Text("Rescan names") }
    if (!controller.active) {
      Spacer(Modifier.height(Dimens.InlineSpacing))
      OutlinedButton(
        onClick = { controller.openLsposed() },
        modifier = Modifier.fillMaxWidth(),
      ) { Text("Open LSPosed") }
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
        "Search a name, then pick who the tests talk to",
        shape,
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(Dimens.InlineSpacing),
        ) {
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
          controller.contactResults.forEachIndexed { index, c ->
            ContactRow(c, index == controller.testTargetIndex) {
              controller.selectTestTarget(index)
            }
          }
        }
      }
    }
    row { shape -> RunCard(controller, shape) }
  }
}

@Composable
private fun RunCard(controller: WapController, shape: Shape) {
  val target = controller.testTarget
  val steps = controller.testSteps
  val running = controller.testRunning
  val finished = steps.count { it.state.finished }
  val failed = steps.count { it.state == StepState.Fail }
  val warned = steps.count { it.state == StepState.Warn }
  val passed = steps.count { it.state == StepState.Pass }
  FieldCard(
    "Run all tests",
    if (target != null) {
      "${target.name.ifEmpty { "(no name)" }} · ${SelfTest.names.size} steps"
    } else {
      "Search for a contact above to enable the tests"
    },
    shape,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.InlineSpacing)) {
      Row(horizontalArrangement = Arrangement.spacedBy(Dimens.InlineSpacing)) {
        Button(
          onClick = { controller.runSelfTests() },
          enabled = target != null && !running,
          modifier = Modifier.weight(1f),
        ) {
          Text(
            when {
              running -> "Running…"
              steps.isEmpty() -> "Run"
              else -> "Run again"
            },
          )
        }
        if (running) {
          OutlinedButton(
            onClick = { controller.stopSelfTests() },
            modifier = Modifier.weight(1f),
          ) { Text("Stop") }
        }
      }
      if (steps.isNotEmpty()) {
        LinearProgressIndicator(
          progress = { finished.toFloat() / steps.size },
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          buildList {
            add("$passed passed")
            if (failed > 0) add("$failed failed")
            if (warned > 0) add("$warned warning${if (warned > 1) "s" else ""}")
          }.joinToString(" · "),
          style = MaterialTheme.typography.bodyMedium,
          color =
            if (failed > 0) {
              MaterialTheme.colorScheme.error
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
      }
    }
  }
}

private val StepState.finished: Boolean
  get() = this != StepState.Pending && this != StepState.Running

@Composable
private fun StepList(steps: List<TestStep>) {
  RowGroup {
    steps.forEach { step -> row { shape -> StepRow(step, shape) } }
  }
}

@Composable
private fun StepRow(step: TestStep, shape: Shape) {
  WapCard(shape = shape, verticalPadding = Dimens.CardCompactVerticalPadding) {
    Row(verticalAlignment = Alignment.Top) {
      Box(
        Modifier.size(24.dp).padding(end = Dimens.InlineSpacing),
        contentAlignment = Alignment.Center,
      ) {
        if (step.state == StepState.Running) {
          CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        } else {
          Text(
            step.state.glyph,
            style = MaterialTheme.typography.titleMedium,
            color = step.state.color(),
          )
        }
      }
      Column(Modifier.weight(1f)) {
        Text(step.name, style = MaterialTheme.typography.bodyLarge)
        if (step.detail.isNotEmpty()) {
          Text(
            step.detail,
            style =
              MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
              ),
            color =
              if (step.state == StepState.Fail) {
                MaterialTheme.colorScheme.error
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
          )
        }
      }
      if (step.millis > 0) {
        Text(
          "${step.millis} ms",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

private val StepState.glyph: String
  get() =
    when (this) {
      StepState.Pass -> "✓"
      StepState.Fail -> "✗"
      StepState.Warn -> "!"
      StepState.Skipped -> "–"
      else -> "○"
    }

@Composable
private fun StepState.color(): Color =
  when (this) {
    StepState.Pass -> MaterialTheme.colorScheme.primary
    StepState.Fail -> MaterialTheme.colorScheme.error
    StepState.Warn -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.outline
  }

@Composable
private fun ContactRow(c: ContactResult, selected: Boolean, onSelect: () -> Unit,) {
  Row(
    Modifier.fillMaxWidth().clickable { onSelect() },
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = onSelect)
    Column(Modifier.weight(1f).padding(vertical = Dimens.XxsPadding)) {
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

// plain text for bug reports: versions, what is missing, what the tests said
private fun buildReport(controller: WapController): String =
  buildString {
    val m = controller.mapping
    appendLine("WAP status")
    appendLine("module: ${if (controller.active) "active" else "disabled"}")
    if (m != null) {
      appendLine(
        "whatsapp: ${m.version.ifEmpty { "?" }} · mapping ${m.mapping}" +
          (if (m.exact) "" else " (no table)"),
      )
    }
    val checks = controller.statusChecks
    appendLine("methods: ${checks.count { it.found }}/${checks.size}")
    checks
      .filter {
        !it.found
      }.forEach { appendLine("  ✗ ${it.name}: ${it.detail}") }
    if (controller.testSteps.isNotEmpty()) {
      appendLine("self test:")
      controller.testSteps.forEach {
        val note = it.detail.replace("\n", "; ")
        val tail = if (note.isEmpty()) "" else ": $note"
        appendLine("  ${it.state.glyph} ${it.name}$tail")
      }
    }
  }.trim()

private fun copyReport(context: Context, report: String) {
  val cm =
    context.getSystemService(
      Context.CLIPBOARD_SERVICE,
    ) as ClipboardManager
  cm.setPrimaryClip(ClipData.newPlainText("WAP status", report))
}
