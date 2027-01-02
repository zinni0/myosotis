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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zinni0.myosotis.app.MetaPart
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.UiState
import io.github.zinni0.myosotis.app.format.formatDue
import io.github.zinni0.myosotis.app.format.formatShortDate
import io.github.zinni0.myosotis.app.metaParts
import io.github.zinni0.myosotis.app.priorityBars
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.Task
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
    val check = taskCheck(task, checked, actions)
    val label = stringResource(if (checked) R.string.reopen_task else R.string.check_task)
    Card(
        modifier = Modifier.fillMaxWidth().lifted(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        // Erneutes Antippen öffnet Erledigtes wieder.
        Row(
            Modifier.checks(check, label).padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CheckSquare(checked = check.checked, enabled = check.enabled)
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Title(task.title, checked)
                MetaLine(task, state, checked)
            }
            if (!checked) LevelBars(task.priority)
            RowMenu(task.title, menuEntries(task, state, checked, actions) { expanded = true })
        }
        if (!checked) SubtaskList(task, state, expanded, { expanded = it }, actions)
    }
}

@Composable
private fun menuEntries(
    task: Task,
    state: UiState,
    checked: Boolean,
    actions: ListActions,
    onAddSubtask: () -> Unit,
): List<Pair<String, () -> Unit>> {
    val edit = stringResource(R.string.edit)
    val editEntry = edit to { actions.edit(task.id) }
    // Erledigtes lässt sich nur bearbeiten.
    if (checked) return listOf(editEntry)
    val skip = stringResource(R.string.not_today)
    val undoSkip = stringResource(R.string.undo_skip)
    val add = stringResource(R.string.add_subtask)
    return listOfNotNull(
        editEntry,
        if (state.canSkip(task)) skip to { actions.skip(task.id) } else null,
        if (task.canUndoSkip) undoSkip to { actions.undoSkip(task) } else null,
        add to onAddSubtask,
    )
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
    val parts = if (checked) emptyList() else state.metaParts(task)
    val overdue = MetaPart.Overdue in parts
    // "Überfällig" steht schon über dem Abschnitt, hier sagen es Farbe und Stärke.
    val shown = parts.filter { it != MetaPart.Overdue }.map { metaText(it, state.today) }
    val text = if (checked) stringResource(R.string.done_section) else shown.joinToString(" · ")
    if (text.isEmpty()) return
    // Vorgelesen wird das Wort trotzdem.
    val spoken = if (overdue) "${stringResource(R.string.overdue)}, $text" else text
    Text(
        text,
        Modifier.clearAndSetSemantics { this.text = AnnotatedString(spoken) },
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (overdue) FontWeight.SemiBold else null,
        color = if (overdue) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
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

/** Die Stufe als fünf Balken. Leere haben einen Rand, so sind sie auch auf Hell zu sehen. */
@Composable
private fun LevelBars(priority: Priority) {
    val label = stringResource(R.string.level_of_five, priority.level, stringResource(priority.label()))
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier.padding(horizontal = 4.dp).semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        priorityBars(priority).forEach {
            val shape = RoundedCornerShape(2.dp)
            Box(
                Modifier
                    .size(width = 4.dp, height = it.height.dp)
                    .background(if (it.filled) accent else Color.Transparent, shape)
                    .border(1.dp, accent, shape),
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
