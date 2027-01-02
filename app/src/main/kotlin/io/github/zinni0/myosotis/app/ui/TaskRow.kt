package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zinni0.myosotis.app.MetaPart
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.UiState
import io.github.zinni0.myosotis.app.format.formatDue
import io.github.zinni0.myosotis.app.format.formatShortDate
import io.github.zinni0.myosotis.app.metaParts
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.canReopen
import io.github.zinni0.myosotis.core.canUndoSkip
import java.time.LocalDate

/** Kompakte Zeile: Haken, Titel, eine Meta-Zeile, Stufe. [checked] zeigt eine erledigte Runde. */
@Composable
fun TaskRow(
    task: Task,
    state: UiState,
    checked: Boolean,
    actions: ListActions,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card(
        onClick = { actions.edit(task.id) },
        modifier = Modifier.fillMaxWidth().lifted(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Row(Modifier.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            CheckCircle(task.title, checked, enabled = !checked || task.canReopen) {
                if (checked) actions.reopen(task) else actions.done(task.id)
            }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Title(task.title, checked)
                MetaLine(task, state, checked)
            }
            if (!checked) {
                LevelDots(task.priority)
                RowMenu(task.title, menuEntries(task, state, actions) { expanded = true })
            }
        }
        if (!checked) SubtaskList(task, state, expanded, { expanded = it }, actions)
    }
}

@Composable
private fun menuEntries(
    task: Task,
    state: UiState,
    actions: ListActions,
    onAddSubtask: () -> Unit,
): List<Pair<String, () -> Unit>> {
    val skip = stringResource(R.string.not_today)
    val undoSkip = stringResource(R.string.undo_skip)
    val add = stringResource(R.string.add_subtask)
    return listOfNotNull(
        if (state.canSkip(task)) skip to { actions.skip(task.id) } else null,
        if (task.canUndoSkip) undoSkip to { actions.undoSkip(task) } else null,
        add to onAddSubtask,
    )
}

/** Erneutes Antippen öffnet Erledigtes wieder. */
@Composable
private fun CheckCircle(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onCheck: () -> Unit,
) {
    val label = stringResource(if (checked) R.string.reopen_task else R.string.check_task, title)
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(48.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox) { onCheck() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .background(if (checked) accent else Color.Transparent, CircleShape)
                .border(2.dp, accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Text("✓", color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun Title(
    title: String,
    checked: Boolean,
) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        textDecoration = if (checked) TextDecoration.LineThrough else null,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun MetaLine(
    task: Task,
    state: UiState,
    checked: Boolean,
) {
    val text = if (checked) AnnotatedString(stringResource(R.string.done_section)) else openMeta(task, state)
    if (text.isEmpty()) return
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Überfälliges zuerst und mit Wort, damit es nicht nur an der Farbe hängt. */
@Composable
private fun openMeta(
    task: Task,
    state: UiState,
): AnnotatedString {
    val overdueStyle = SpanStyle(color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
    val texts = state.metaParts(task).map { it to metaText(it, state.today) }
    return buildAnnotatedString {
        texts.forEachIndexed { index, (part, text) ->
            if (index > 0) append(" · ")
            if (part == MetaPart.Overdue) withStyle(overdueStyle) { append(text) } else append(text)
        }
    }
}

@Composable
private fun metaText(
    part: MetaPart,
    today: LocalDate,
): String =
    when (part) {
        MetaPart.Overdue -> stringResource(R.string.overdue)
        is MetaPart.StartsOn -> stringResource(R.string.starts_on, formatShortDate(part.date, today))
        is MetaPart.Until -> stringResource(R.string.until, formatDue(part.deadline, today))
        is MetaPart.Missed -> stringResource(R.string.missed_rounds, part.rounds)
        is MetaPart.OpenSince -> pluralStringResource(R.plurals.open_since, part.days, part.days)
        MetaPart.Repeats -> stringResource(R.string.repeats)
        is MetaPart.Postponed -> stringResource(R.string.postponed_short, part.count)
    }

/** Die Stufe als fünf Punkte, die Zahl der gefüllten sagt sie auch ohne Farbe. */
@Composable
private fun LevelDots(priority: Priority) {
    val label = stringResource(R.string.level_of_five, priority.level, stringResource(priority.label()))
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier.padding(horizontal = 4.dp).semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Priority.entries.indices.forEach {
            val filled = it < priority.level
            Box(
                Modifier
                    .size(6.dp)
                    .background(if (filled) accent else Color.Transparent, CircleShape)
                    .border(1.dp, accent, CircleShape),
            )
        }
    }
}

@Composable
private fun RowMenu(
    title: String,
    entries: List<Pair<String, () -> Unit>>,
) {
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.more_actions, title)
    Box {
        TextButton(
            onClick = { open = true },
            modifier = Modifier.size(48.dp).semantics { contentDescription = label },
        ) {
            Text("⋮", style = MaterialTheme.typography.titleLarge)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            entries.forEach { (text, action) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        open = false
                        action()
                    },
                )
            }
        }
    }
}
