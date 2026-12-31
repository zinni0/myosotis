package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.Problem
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.UiState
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
            if (state.tasks.isEmpty() && state.problem == null) {
                Text(stringResource(R.string.no_tasks), Modifier.padding(16.dp))
            }
            LazyColumn(contentPadding = BUTTON_SPACE) {
                items(state.tasks, key = Task::id) { task ->
                    TaskRow(task, onEdit, onDone)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun ProblemText(problem: Problem?) {
    if (problem == null) return
    val text = if (problem == Problem.UNREADABLE) R.string.problem_unreadable else R.string.problem_save_failed
    Text(stringResource(text), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun TaskRow(
    task: Task,
    onEdit: (String) -> Unit,
    onDone: (String) -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable { onEdit(task.id) },
        supportingContent = { TaskDetails(task) },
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

@Preview(showBackground = true)
@Composable
private fun TaskListPreview() {
    MaterialTheme {
        TaskListScreen(UiState(tasks = SampleData.tasks), onAdd = {}, onEdit = {}, onDone = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun UnreadablePreview() {
    MaterialTheme {
        TaskListScreen(UiState(problem = Problem.UNREADABLE), onAdd = {}, onEdit = {}, onDone = {})
    }
}
