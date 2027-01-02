package io.github.zinni0.myosotis.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.FOLD_MILLIS
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.SubtaskLine
import io.github.zinni0.myosotis.app.UiState
import io.github.zinni0.myosotis.app.format.formatShortDate
import io.github.zinni0.myosotis.core.SubtaskState
import io.github.zinni0.myosotis.core.Task

/** Zugeklappt nur, was dran oder schon abgehakt ist. Aufgeklappt alles samt Eingabe. */
@Composable
fun SubtaskList(
    task: Task,
    state: UiState,
    expanded: Boolean,
    onExpand: (Boolean) -> Unit,
    actions: ListActions,
) {
    val lines = state.subtaskLines(task)
    val shown = if (expanded) lines else lines.filter { it.state != SubtaskState.AHEAD }
    Column(Modifier.animateContentSize(tween(FOLD_MILLIS)).padding(start = 48.dp, end = 16.dp)) {
        if (shown.isNotEmpty() || expanded) {
            // Abgesetzt in der Farbe des Hintergrunds.
            val inset = MaterialTheme.colorScheme.background
            Column(Modifier.fillMaxWidth().background(inset, RoundedCornerShape(12.dp)).padding(end = 8.dp)) {
                shown.forEach { SubtaskRow(task.id, it, state, actions) }
                if (expanded) {
                    Box(Modifier.padding(start = 8.dp, bottom = 8.dp)) { QuickAdd { actions.addSubtask(task.id, it) } }
                }
            }
        }
        if (expanded || shown.size < lines.size) {
            val label =
                if (expanded) {
                    stringResource(R.string.show_less)
                } else {
                    stringResource(R.string.show_all_subtasks, lines.size)
                }
            TextButton(onClick = { onExpand(!expanded) }) { Text(label) }
        }
    }
}

@Composable
private fun SubtaskRow(
    taskId: String,
    line: SubtaskLine,
    state: UiState,
    actions: ListActions,
) {
    val checked = line.state == SubtaskState.CHECKED
    val label = stringResource(if (checked) R.string.reopen_task else R.string.check_task, line.subtask.title)
    Row(verticalAlignment = Alignment.CenterVertically) {
        CheckSquare(
            label = label,
            checked = checked,
            enabled = checked || line.canCheck,
            onToggle = {
                if (checked) {
                    actions.uncheckSubtask(taskId, line.subtask.id)
                } else {
                    actions.checkSubtask(taskId, line.subtask.id)
                }
            },
            size = 18.dp,
            corner = 6.dp,
            outline = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column {
            Text(line.subtask.title, style = MaterialTheme.typography.bodyMedium)
            val hint = hint(line, state)
            if (hint.isNotEmpty()) {
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun hint(
    line: SubtaskLine,
    state: UiState,
): String =
    listOfNotNull(
        if (line.subtask.carried) stringResource(R.string.carried) else null,
        if (line.subtask.once) stringResource(R.string.kind_once) else null,
        if (line.missed > 0) stringResource(R.string.missed_rounds, line.missed) else null,
        line.again?.let { stringResource(R.string.again_on, formatShortDate(it, state.today)) },
    ).joinToString(" · ")

@Composable
private fun QuickAdd(onAdd: (String) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    val add = {
        onAdd(title)
        title = ""
    }
    OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text(stringResource(R.string.add_subtask)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { add() }),
        trailingIcon = { TextButton(onClick = add) { Text("+") } },
        modifier = Modifier.fillMaxWidth(),
    )
}
