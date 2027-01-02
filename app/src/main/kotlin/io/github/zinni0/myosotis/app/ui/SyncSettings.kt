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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.CredentialProblem
import io.github.zinni0.myosotis.app.MIN_PASSWORD_LENGTH
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.SyncSetup
import kotlinx.coroutines.launch

class SyncActions(
    val load: suspend () -> Unit = {},
    val setUp: suspend (token: String, password: String, repeated: String) -> CredentialProblem? = { _, _, _ -> null },
    val remove: suspend () -> Unit = {},
)

/** Ob der Abgleich eingerichtet ist. Gespeicherte Werte werden nie angezeigt. */
@Composable
fun SyncSettings(
    setup: SyncSetup?,
    actions: SyncActions,
) {
    var entering by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { actions.load() }
    if (setup == null) return
    SyncStatus(setup)
    FlowRow {
        TextButton(onClick = { entering = true }) {
            Text(stringResource(if (setup == SyncSetup.NONE) R.string.sync_set_up else R.string.sync_enter_again))
        }
        if (setup != SyncSetup.NONE) {
            TextButton(onClick = { removing = true }) { Text(stringResource(R.string.sync_remove)) }
        }
    }
    if (entering) CredentialsDialog(actions.setUp) { entering = false }
    if (removing) {
        RemoveDialog(onClose = { removing = false }) {
            removing = false
            scope.launch { actions.remove() }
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
private fun RemoveDialog(
    onClose: () -> Unit,
    onRemove: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.sync_remove_question)) },
        confirmButton = { TextButton(onClick = onRemove) { Text(stringResource(R.string.sync_remove)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Die Eingaben leben nur, solange der Dialog offen ist, und werden nicht mit dem Zustand gespeichert. */
@Composable
private fun CredentialsDialog(
    onSave: suspend (String, String, String) -> CredentialProblem?,
    onClose: () -> Unit,
) {
    val token = remember { TextFieldState() }
    val password = remember { TextFieldState() }
    val repeated = remember { TextFieldState() }
    var problem by remember { mutableStateOf<CredentialProblem?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val save: () -> Unit = {
        saving = true
        scope.launch {
            problem = onSave(token.text.toString(), password.text.toString(), repeated.text.toString())
            saving = false
            if (problem == null) onClose()
        }
    }
    AlertDialog(
        // Während des Speicherns bliebe sonst eine Fehlermeldung ungesehen.
        onDismissRequest = { if (!saving) onClose() },
        title = { Text(stringResource(R.string.sync_title)) },
        confirmButton = { TextButton(onClick = save, enabled = !saving) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onClose, enabled = !saving) { Text(stringResource(R.string.cancel)) } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Außerhalb des scrollbaren Teils, damit die Meldung immer zu sehen ist.
                CredentialError(problem)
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
        Column { SyncSettings(SyncSetup.UNREADABLE, SyncActions()) }
    }
}
