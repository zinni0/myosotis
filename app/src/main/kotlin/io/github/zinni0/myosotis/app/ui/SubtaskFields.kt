package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.SubtaskDraft
import io.github.zinni0.myosotis.app.SubtaskKind
import io.github.zinni0.myosotis.core.RepeatUnit

@Composable
fun SubtaskFields(
    subtasks: List<SubtaskDraft>,
    onChange: (List<SubtaskDraft>) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.subtasks), style = MaterialTheme.typography.labelLarge)
        subtasks.forEach { subtask ->
            SubtaskEditor(
                subtask,
                onChange = { edited -> onChange(subtasks.map { if (it.id == edited.id) edited else it }) },
                onRemove = { onChange(subtasks.filterNot { it.id == subtask.id }) },
            )
            HorizontalDivider()
        }
        TextButton(onClick = { onChange(subtasks + SubtaskDraft()) }) { Text(stringResource(R.string.add_subtask)) }
    }
}

@Composable
private fun SubtaskEditor(
    subtask: SubtaskDraft,
    onChange: (SubtaskDraft) -> Unit,
    onRemove: () -> Unit,
) {
    OutlinedTextField(
        value = subtask.title,
        onValueChange = { onChange(subtask.copy(title = it)) },
        label = { Text(stringResource(R.string.title)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Choice(R.string.subtask_kind, SubtaskKind.entries, subtask.kind, { it.label() }) {
        onChange(subtask.copy(kind = it))
    }
    if (subtask.kind == SubtaskKind.OWN_RHYTHM) {
        OutlinedTextField(
            value = subtask.interval,
            onValueChange = { onChange(subtask.copy(interval = it)) },
            label = { Text(stringResource(R.string.interval)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        Choice(R.string.unit, RepeatUnit.entries, subtask.unit, { it.label() }) { onChange(subtask.copy(unit = it)) }
    }
    SwitchRow(R.string.can_do_early, subtask.early) { onChange(subtask.copy(early = it)) }
    TextButton(onClick = onRemove) { Text(stringResource(R.string.remove_subtask)) }
}
