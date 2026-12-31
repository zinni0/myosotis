package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.Problem
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.UiState
import io.github.zinni0.myosotis.app.WEEK_CHOICES
import io.github.zinni0.myosotis.app.format.formatDue
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.Task

/** Platz, damit der Knopf die letzte Zeile nicht verdeckt. */
private val BUTTON_SPACE = PaddingValues(bottom = 88.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    state: UiState,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onDone: (String) -> Unit,
    onWeeks: (Int) -> Unit = {},
    onDigestTimes: (DigestTimes) -> Unit = {},
    hints: @Composable () -> Unit = {},
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        floatingActionButton = {
            if (state.problem != Problem.UNREADABLE) {
                ExtendedFloatingActionButton(onClick = onAdd) { Text(stringResource(R.string.add_task)) }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            ProblemText(state.problem)
            hints()
            if (state.problem != Problem.UNREADABLE) DigestTimesRow(state.digestTimes, onDigestTimes)
            if (state.tasks.isNotEmpty()) WeeksChoice(state.weeks, onWeeks)
            if (state.tasks.isEmpty() && state.problem == null) {
                Text(stringResource(R.string.no_tasks), Modifier.padding(16.dp))
            }
            LazyColumn(contentPadding = BUTTON_SPACE) {
                items(state.tasks, key = Task::id) { task ->
                    TaskRow(task, state.daysOpen(task), state.postponements(task), state.weeks, onEdit, onDone)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun ProblemText(problem: Problem?) {
    if (problem == null) return
    val text =
        when (problem) {
            Problem.UNREADABLE -> R.string.problem_unreadable
            Problem.SAVE_FAILED -> R.string.problem_save_failed
            Problem.DIGEST_TIMES -> R.string.problem_digest_times
        }
    Text(stringResource(text), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun TaskRow(
    task: Task,
    daysOpen: Int,
    postponements: Int,
    weeks: Int,
    onEdit: (String) -> Unit,
    onDone: (String) -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable { onEdit(task.id) },
        supportingContent = {
            Column {
                DaysOpenText(daysOpen)
                TaskDetails(task)
                PostponementText(postponements, weeks)
            }
        },
        trailingContent = {
            if (!task.isDone) {
                TextButton(onClick = { onDone(task.id) }) { Text(stringResource(R.string.done)) }
            }
        },
    ) {
        Text(task.title)
    }
}

@Composable
private fun TaskDetails(task: Task) {
    Column {
        if (task.isDone) Text(stringResource(R.string.is_done))
        Text(stringResource(R.string.remind_from_value, formatDue(task.remindFrom)))
        task.deadline?.let { Text(stringResource(R.string.deadline_value, formatDue(it))) }
        val repeat = if (task.repeat == null) "" else " · " + stringResource(R.string.repeats)
        Text(stringResource(task.priority.label()) + repeat)
    }
}

@Composable
private fun WeeksChoice(
    weeks: Int,
    onSelect: (Int) -> Unit,
) {
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.postponements_weeks), Modifier.align(Alignment.CenterVertically))
        WEEK_CHOICES.forEach {
            FilterChip(selected = it == weeks, onClick = { onSelect(it) }, label = { Text(it.toString()) })
        }
    }
}

/** Zeigt Verpasstes, am ersten Tag bleibt die Zeile weg. */
@Composable
private fun DaysOpenText(days: Int) {
    if (days == 0) return
    Text(pluralStringResource(R.plurals.open_since, days, days), color = MaterialTheme.colorScheme.error)
}

/** Ohne Aufschub bleibt die Zeile weg. */
@Composable
fun PostponementText(
    count: Int,
    weeks: Int,
) {
    if (count == 0) return
    val period = pluralStringResource(R.plurals.last_weeks, weeks, weeks)
    Text(stringResource(R.string.postponed_count, count, period), color = MaterialTheme.colorScheme.tertiary)
}

@Preview(showBackground = true)
@Composable
private fun TaskListPreview() {
    MaterialTheme {
        TaskListScreen(SampleData.state, onAdd = {}, onEdit = {}, onDone = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun UnreadablePreview() {
    MaterialTheme {
        TaskListScreen(UiState(problem = Problem.UNREADABLE), onAdd = {}, onEdit = {}, onDone = {})
    }
}
