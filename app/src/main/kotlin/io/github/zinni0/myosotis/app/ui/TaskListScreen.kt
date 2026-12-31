package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.Problem
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.UiState
import io.github.zinni0.myosotis.app.WEEK_CHOICES
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.Task

/** Unten Platz, damit der Knopf die letzte Karte nicht verdeckt. */
private val LIST_PADDING = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 88.dp)

private const val DONE_HEADER = "done-header"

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
            TaskList(state, onEdit, onDone)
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

/** Offenes oben, Erledigtes darunter unter eigener Überschrift. */
@Composable
private fun TaskList(
    state: UiState,
    onEdit: (String) -> Unit,
    onDone: (String) -> Unit,
) {
    LazyColumn(contentPadding = LIST_PADDING, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.openTasks, key = Task::id) { TaskCard(it, state, onEdit, onDone) }
        if (state.doneTasks.isNotEmpty()) {
            item(key = DONE_HEADER) { SectionHeader(R.string.done_section) }
            items(state.doneTasks, key = Task::id) { TaskCard(it, state, onEdit, onDone) }
        }
    }
}

@Composable
private fun SectionHeader(text: Int) {
    Column(Modifier.padding(top = 16.dp)) {
        HorizontalDivider()
        Text(stringResource(text), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
    }
}

/** Eine Zeile mit Auswahlmenü, damit nichts umbricht. */
@Composable
private fun WeeksChoice(
    weeks: Int,
    onSelect: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(horizontal = 16.dp)) {
        TextButton(onClick = { open = true }) {
            Text(stringResource(R.string.postponements_period, lastWeeks(weeks)) + " ▾")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            WEEK_CHOICES.forEach {
                DropdownMenuItem(
                    text = { Text(lastWeeks(it)) },
                    onClick = {
                        open = false
                        onSelect(it)
                    },
                )
            }
        }
    }
}

@Composable
private fun lastWeeks(weeks: Int) = pluralStringResource(R.plurals.last_weeks, weeks, weeks)

/** Ohne Aufschub bleibt die Zeile weg. */
@Composable
fun PostponementText(
    count: Int,
    weeks: Int,
    color: Color = MaterialTheme.colorScheme.tertiary,
) {
    if (count == 0) return
    Text(stringResource(R.string.postponed_count, count, lastWeeks(weeks)), color = color)
}

@Preview(showBackground = true)
@Composable
private fun TaskListPreview() {
    MyosotisTheme {
        TaskListScreen(SampleData.state, onAdd = {}, onEdit = {}, onDone = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun UnreadablePreview() {
    MyosotisTheme {
        TaskListScreen(UiState(problem = Problem.UNREADABLE), onAdd = {}, onEdit = {}, onDone = {})
    }
}
