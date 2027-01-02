package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.zinni0.myosotis.app.Problem
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.UiState
import io.github.zinni0.myosotis.app.WEEK_CHOICES

/** Uhrzeiten des Tagesplans, Zeitraum der Aufschübe und Zugangsdaten für den Abgleich. */
@Composable
fun SettingsDialog(
    state: UiState,
    actions: ListActions,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.settings)) },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.ok)) } },
        text = {
            Column {
                // Außerhalb des scrollbaren Teils, damit die Meldung immer zu sehen ist.
                if (state.problem == Problem.DIGEST_TIMES) ProblemText(state.problem)
                if (state.syncRemoveFailed) ErrorText(stringResource(R.string.error_credentials_remove))
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DigestTimesRow(state.digestTimes, actions.digestTimes)
                    WeeksChoice(state.weeks, actions.weeks)
                    SyncSettings(state.sync, state.credentialEntry, state.syncReport, state.zone, actions.sync)
                }
            }
        },
    )
}

@Composable
private fun WeeksChoice(
    weeks: Int,
    onSelect: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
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
fun lastWeeks(weeks: Int) = pluralStringResource(R.plurals.last_weeks, weeks, weeks)
