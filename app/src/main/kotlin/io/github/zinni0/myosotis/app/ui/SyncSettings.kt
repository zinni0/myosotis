package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.CredentialEntry
import io.github.zinni0.myosotis.app.CredentialProblem
import io.github.zinni0.myosotis.app.MIN_PASSWORD_LENGTH
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.SyncRecord
import io.github.zinni0.myosotis.app.SyncReport
import io.github.zinni0.myosotis.app.SyncSetup
import io.github.zinni0.myosotis.app.format.formatDate
import io.github.zinni0.myosotis.app.format.formatTime
import io.github.zinni0.myosotis.core.SyncFailure
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class SyncActions(
    val load: suspend () -> Unit = {},
    val enter: () -> Unit = {},
    val cancel: () -> Unit = {},
    val setUp: (token: String, password: String, repeated: String) -> Unit = { _, _, _ -> },
    val remove: () -> Unit = {},
    val now: () -> Unit = {},
    val resetState: () -> Unit = {},
)

/** Ob der Abgleich eingerichtet ist. Gespeicherte Werte werden nie angezeigt. */
@Composable
fun SyncSettings(
    setup: SyncSetup?,
    entry: CredentialEntry?,
    report: SyncReport,
    zone: ZoneId,
    actions: SyncActions,
) {
    var removing by rememberSaveable { mutableStateOf(false) }
    var resetting by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { actions.load() }
    if (setup == null) return
    SyncStatus(setup)
    if (setup == SyncSetup.READY) SyncOutcome(report, zone, actions) { resetting = true }
    FlowRow {
        TextButton(onClick = actions.enter) {
            Text(stringResource(if (setup == SyncSetup.NONE) R.string.sync_set_up else R.string.sync_enter_again))
        }
        if (setup != SyncSetup.NONE) {
            TextButton(onClick = { removing = true }) { Text(stringResource(R.string.sync_remove)) }
        }
    }
    entry?.let { CredentialsDialog(it, actions) }
    if (removing) {
        ConfirmDialog(R.string.sync_remove_question, R.string.sync_remove, onClose = { removing = false }) {
            removing = false
            actions.remove()
        }
    }
    if (resetting) {
        ConfirmDialog(
            R.string.sync_reset_question,
            R.string.sync_reset_state,
            R.string.sync_reset_consequences,
            onClose = { resetting = false },
        ) {
            resetting = false
            actions.resetState()
        }
    }
}

@Composable
private fun SyncStatus(setup: SyncSetup) {
    val text =
        when (setup) {
            SyncSetup.NONE -> R.string.sync_none
            SyncSetup.READY -> R.string.sync_ready
            SyncSetup.UNREADABLE -> R.string.sync_unreadable
        }
    val color =
        if (setup == SyncSetup.UNREADABLE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Text(stringResource(text), color = color)
}

@Composable
private fun SyncOutcome(
    report: SyncReport,
    zone: ZoneId,
    actions: SyncActions,
    onReset: () -> Unit,
) {
    val last = report.record.lastSuccess?.atZone(zone)
    val text =
        if (last == null) {
            stringResource(R.string.sync_never)
        } else {
            stringResource(R.string.sync_last, formatDate(last.toLocalDate()), formatTime(last.toLocalTime()))
        }
    Text(text)
    report.record.failure?.let { ErrorText(stringResource(it.label())) }
    if (report.record.failure == SyncFailure.BASE_DAMAGED) {
        TextButton(onClick = onReset, enabled = !report.running) {
            Text(stringResource(R.string.sync_reset_state))
        }
    }
    TextButton(onClick = actions.now, enabled = !report.running) {
        Text(stringResource(if (report.running) R.string.sync_running else R.string.sync_now))
    }
}

@Composable
private fun ConfirmDialog(
    question: Int,
    confirm: Int,
    consequences: Int? = null,
    onClose: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(question)) },
        text = consequences?.let { { Text(stringResource(it)) } },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(confirm)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Die Eingaben leben nur, solange der Dialog offen ist, und werden nicht mit dem Zustand gespeichert. */
@Composable
private fun CredentialsDialog(
    entry: CredentialEntry,
    actions: SyncActions,
) {
    val token = remember { TextFieldState() }
    val password = remember { TextFieldState() }
    val repeated = remember { TextFieldState() }
    val save: () -> Unit = {
        actions.setUp(token.text.toString(), password.text.toString(), repeated.text.toString())
    }
    AlertDialog(
        onDismissRequest = actions.cancel,
        title = { Text(stringResource(R.string.sync_title)) },
        confirmButton = { TextButton(onClick = save, enabled = !entry.saving) { Text(stringResource(R.string.save)) } },
        dismissButton = {
            TextButton(onClick = actions.cancel, enabled = !entry.saving) { Text(stringResource(R.string.cancel)) }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Außerhalb des scrollbaren Teils, damit die Meldung immer zu sehen ist.
                CredentialError(entry.problem)
                Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    SecretField(token, R.string.sync_token)
                    SecretField(password, R.string.sync_password)
                    SecretField(repeated, R.string.sync_password_repeat)
                    Text(stringResource(R.string.sync_password_hint, MIN_PASSWORD_LENGTH))
                }
            }
        },
    )
}

/** Verdeckt, ohne Kopieren, Autokorrektur und Vorschläge. */
@Composable
private fun SecretField(
    state: TextFieldState,
    label: Int,
) {
    OutlinedSecureTextField(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        textObfuscationMode = TextObfuscationMode.Hidden,
    )
}

@Composable
private fun CredentialError(problem: CredentialProblem?) {
    val text =
        when (problem) {
            null -> {
                return
            }

            CredentialProblem.TOKEN_MISSING -> {
                stringResource(R.string.error_token_missing)
            }

            CredentialProblem.PASSWORD_TOO_SHORT -> {
                stringResource(R.string.error_password_too_short, MIN_PASSWORD_LENGTH)
            }

            CredentialProblem.PASSWORDS_DIFFER -> {
                stringResource(R.string.error_passwords_differ)
            }

            CredentialProblem.SAVE_FAILED -> {
                stringResource(R.string.error_credentials_save)
            }
        }
    ErrorText(text)
}

@Preview(showBackground = true)
@Composable
private fun SyncSettingsPreview() {
    MyosotisTheme {
        val report = SyncReport(SyncRecord(Instant.EPOCH, SyncFailure.OFFLINE))
        Column { SyncSettings(SyncSetup.READY, null, report, ZoneOffset.UTC, SyncActions()) }
    }
}
