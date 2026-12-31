package io.github.zinni0.myosotis.app.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.format.pickerDate
import io.github.zinni0.myosotis.app.format.toPickerMillis
import io.github.zinni0.myosotis.core.SUPPORTED_YEARS
import java.time.LocalDate
import java.time.LocalTime

/** So weit reicht die Auswahl, spätere Daten aus der Datei bleiben trotzdem sichtbar. */
private const val LAST_PICKABLE_YEAR = 2100

private val DEFAULT_TIME = LocalTime.of(9, 0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(
    date: LocalDate,
    onClose: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = date.toPickerMillis(),
            yearRange = SUPPORTED_YEARS.first..maxOf(LAST_PICKABLE_YEAR, date.year),
        )
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            OkButton {
                state.selectedDateMillis?.let { onPick(pickerDate(it)) }
                onClose()
            }
        },
        dismissButton = { CancelButton(onClose) },
    ) {
        DatePicker(state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(
    time: LocalTime?,
    onClose: () -> Unit,
    onPick: (LocalTime) -> Unit,
) {
    val initial = time ?: DEFAULT_TIME
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {
            OkButton {
                onPick(LocalTime.of(state.hour, state.minute))
                onClose()
            }
        },
        dismissButton = { CancelButton(onClose) },
        text = { TimeInput(state) },
    )
}

@Composable
private fun OkButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(stringResource(R.string.ok)) }
}

@Composable
private fun CancelButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(stringResource(R.string.cancel)) }
}
