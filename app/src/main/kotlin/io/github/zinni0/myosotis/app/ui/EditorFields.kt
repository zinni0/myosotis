package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.DraftError
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.RepeatDraft
import io.github.zinni0.myosotis.app.format.formatDate
import io.github.zinni0.myosotis.app.format.formatTime
import io.github.zinni0.myosotis.core.DueDate
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit
import java.time.DayOfWeek

/** Auswahl genau eines Werts. */
@Composable
fun <T> Choice(
    heading: Int,
    values: List<T>,
    selected: T,
    label: (T) -> Int,
    onSelect: (T) -> Unit,
) {
    Column {
        Text(stringResource(heading), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            values.forEach {
                FilterChip(
                    selected = it == selected,
                    onClick = { onSelect(it) },
                    label = { Text(stringResource(label(it))) },
                )
            }
        }
    }
}

/** Abgewählte Tage sind nicht möglich. */
@Composable
fun DaysChoice(
    selected: Set<DayOfWeek>,
    onChange: (Set<DayOfWeek>) -> Unit,
) {
    val names = stringArrayResource(R.array.weekdays)
    Column {
        Text(stringResource(R.string.days), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayOfWeek.entries.forEach { day ->
                FilterChip(
                    selected = day in selected,
                    onClick = { onChange(if (day in selected) selected - day else selected + day) },
                    label = { Text(names[day.ordinal]) },
                )
            }
        }
    }
}

private enum class Dialog { NONE, DATE, TIME }

/** Datum mit freiwilliger Uhrzeit. */
@Composable
fun DueField(
    heading: Int,
    due: DueDate,
    onChange: (DueDate) -> Unit,
) {
    var dialog by rememberSaveable { mutableStateOf(Dialog.NONE) }
    val close = { dialog = Dialog.NONE }
    Column {
        Text(stringResource(heading), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { dialog = Dialog.DATE }) { Text(formatDate(due.date)) }
            OutlinedButton(onClick = { dialog = Dialog.TIME }) {
                Text(due.time?.let(::formatTime) ?: stringResource(R.string.add_time))
            }
            if (due.time != null) {
                TextButton(onClick = { onChange(due.copy(time = null)) }) { Text(stringResource(R.string.remove_time)) }
            }
        }
    }
    when (dialog) {
        Dialog.NONE -> Unit
        Dialog.DATE -> DateDialog(due.date, close) { onChange(due.copy(date = it)) }
        Dialog.TIME -> TimeDialog(due.time, close) { onChange(due.copy(time = it)) }
    }
}

/** [initial] ist der Vorschlag beim Einschalten. */
@Composable
fun OptionalDueField(
    heading: Int,
    due: DueDate?,
    initial: DueDate,
    onChange: (DueDate?) -> Unit,
) {
    SwitchRow(heading, due != null) { onChange(if (it) DueDate(initial.date) else null) }
    if (due != null) DueField(heading, due, onChange)
}

@Composable
private fun SwitchRow(
    label: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun RepeatFields(
    repeat: RepeatDraft?,
    intervalError: Boolean,
    onChange: (RepeatDraft?) -> Unit,
) {
    SwitchRow(R.string.repeat, repeat != null) { onChange(if (it) RepeatDraft() else null) }
    if (repeat == null) return
    OutlinedTextField(
        value = repeat.interval,
        onValueChange = { onChange(repeat.copy(interval = it)) },
        label = { Text(stringResource(R.string.interval)) },
        isError = intervalError,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
    if (intervalError) ErrorText(DraftError.INTERVAL_INVALID)
    Choice(R.string.unit, RepeatUnit.entries, repeat.unit, { it.label() }) { onChange(repeat.copy(unit = it)) }
    Choice(R.string.basis, RepeatBasis.entries, repeat.basis, { it.label() }) { onChange(repeat.copy(basis = it)) }
}
