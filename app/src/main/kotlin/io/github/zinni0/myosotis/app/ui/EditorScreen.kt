package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.DraftError
import io.github.zinni0.myosotis.app.Editor
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.TaskDraft
import io.github.zinni0.myosotis.app.UiState
import io.github.zinni0.myosotis.app.errors
import io.github.zinni0.myosotis.core.Priority

class EditorActions(
    val change: (TaskDraft) -> Unit,
    val save: () -> Unit,
    val close: () -> Unit,
    val delete: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    editor: Editor,
    state: UiState,
    actions: EditorActions,
) {
    val title = if (editor.id == null) R.string.add_task else R.string.edit_task
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(title)) },
                navigationIcon = { TextButton(onClick = actions.close) { Text(stringResource(R.string.back)) } },
                actions = { TextButton(onClick = actions.save) { Text(stringResource(R.string.save)) } },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProblemText(state.problem)
            state.tasks.find { it.id == editor.id }?.let { PostponementText(state.postponements(it), state.weeks) }
            EditorFields(editor, actions.change)
            Button(onClick = actions.save, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.save)) }
            if (editor.id != null) DeleteButton(actions.delete)
        }
    }
}

@Composable
private fun EditorFields(
    editor: Editor,
    onChange: (TaskDraft) -> Unit,
) {
    val draft = editor.draft
    val errors = if (editor.showErrors) draft.errors() else emptySet()
    TextFields(draft, errors, onChange)
    Choice(R.string.priority, Priority.entries, draft.priority, { it.label() }) { onChange(draft.copy(priority = it)) }
    SubtaskFields(draft.subtasks) { onChange(draft.copy(subtasks = it)) }
    if (DraftError.SUBTASK_INTERVAL_INVALID in errors) ErrorText(DraftError.SUBTASK_INTERVAL_INVALID)
    DueField(R.string.remind_from, draft.remindFrom) { onChange(draft.copy(remindFrom = it)) }
    OptionalDueField(R.string.deadline, draft.deadline, draft.remindFrom) { onChange(draft.copy(deadline = it)) }
    // Wird sofort gezeigt, nicht erst beim Speichern.
    if (DraftError.DEADLINE_BEFORE_REMIND_FROM in draft.errors()) ErrorText(DraftError.DEADLINE_BEFORE_REMIND_FROM)
    DaysChoice(draft.days) { onChange(draft.copy(days = it)) }
    if (DraftError.DAYS_MISSING in draft.errors()) ErrorText(DraftError.DAYS_MISSING)
    RepeatFields(draft.repeat, DraftError.INTERVAL_INVALID in errors) { onChange(draft.copy(repeat = it)) }
}

@Composable
private fun TextFields(
    draft: TaskDraft,
    errors: Set<DraftError>,
    onChange: (TaskDraft) -> Unit,
) {
    OutlinedTextField(
        value = draft.title,
        onValueChange = { onChange(draft.copy(title = it)) },
        label = { Text(stringResource(R.string.title)) },
        isError = DraftError.TITLE_MISSING in errors,
        modifier = Modifier.fillMaxWidth(),
    )
    if (DraftError.TITLE_MISSING in errors) ErrorText(DraftError.TITLE_MISSING)
    OutlinedTextField(
        value = draft.notes,
        onValueChange = { onChange(draft.copy(notes = it)) },
        label = { Text(stringResource(R.string.notes)) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Ohne Aufschub bleibt die Zeile weg. */
@Composable
private fun PostponementText(
    count: Int,
    weeks: Int,
) {
    if (count == 0) return
    val text = stringResource(R.string.postponed_count, count, lastWeeks(weeks))
    Text(text, color = MaterialTheme.colorScheme.tertiary)
}

@Composable
fun ErrorText(error: DraftError) {
    Text(stringResource(error.label()), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun DeleteButton(onDelete: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { asking = true }) {
        Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
    }
    if (!asking) return
    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.delete_question)) },
        confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun EditorPreview() {
    MyosotisTheme {
        EditorScreen(SampleData.editor, SampleData.state, actions = EditorActions({}, {}, {}, {}))
    }
}
