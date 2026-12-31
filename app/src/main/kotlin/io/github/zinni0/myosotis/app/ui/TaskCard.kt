package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.UiState
import io.github.zinni0.myosotis.app.format.formatDue
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.Task

/** Eine Aufgabe. Zustand und Stufe stehen auch als Text da, nicht nur als Farbe. */
@Composable
fun TaskCard(
    task: Task,
    state: UiState,
    onEdit: (String) -> Unit,
    onDone: (String) -> Unit,
) {
    Card(
        onClick = { onEdit(task.id) },
        modifier = Modifier.fillMaxWidth(),
        colors = cardColors(task.isDone, state.isOverdue(task)),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TaskHeading(task, state.isOverdue(task))
                TaskDetails(task, state.daysOpen(task))
                PostponementText(state.postponements(task), state.weeks, LocalContentColor.current)
            }
            if (!task.isDone) {
                TextButton(onClick = { onDone(task.id) }) { Text(stringResource(R.string.done)) }
            }
        }
    }
}

@Composable
private fun cardColors(
    done: Boolean,
    overdue: Boolean,
) = with(MaterialTheme.colorScheme) {
    val (container, content) =
        when {
            done -> surfaceContainerLow to onSurfaceVariant
            overdue -> errorContainer to onErrorContainer
            else -> surfaceContainerHighest to onSurface
        }
    CardDefaults.cardColors(containerColor = container, contentColor = content)
}

@Composable
private fun TaskHeading(
    task: Task,
    overdue: Boolean,
) {
    if (overdue) Text(stringResource(R.string.overdue), fontWeight = FontWeight.Bold)
    Text(
        task.title,
        style = MaterialTheme.typography.titleMedium,
        textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
    )
    if (!task.isDone) PriorityBadge(task.priority)
}

/** Ab Stufe 4 hervorgehoben, die Zahl sagt die Stufe auch ohne Farbe. */
@Composable
private fun PriorityBadge(priority: Priority) {
    val colors = MaterialTheme.colorScheme
    val high = priority.level >= Priority.IMPORTANT.level
    Surface(
        color = if (high) colors.primary else colors.surface,
        contentColor = if (high) colors.onPrimary else colors.onSurface,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            stringResource(R.string.level_value, priority.level, stringResource(priority.label())),
            Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun TaskDetails(
    task: Task,
    daysOpen: Int,
) {
    if (daysOpen > 0) Text(pluralStringResource(R.plurals.open_since, daysOpen, daysOpen))
    Text(stringResource(R.string.remind_from_value, formatDue(task.remindFrom)))
    task.deadline?.let { Text(stringResource(R.string.deadline_value, formatDue(it))) }
    if (task.repeat != null) Text(stringResource(R.string.repeats))
}
