package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.R

/** Was den Erinnerungen fehlt. */
data class Permissions(
    val notifications: Boolean = true,
    val exactAlarms: Boolean = true,
)

@Composable
fun PermissionHints(
    permissions: Permissions,
    onAllowNotifications: () -> Unit,
    onAllowExactAlarms: () -> Unit,
) {
    if (!permissions.notifications) Hint(R.string.notifications_off, onAllowNotifications)
    if (!permissions.exactAlarms) Hint(R.string.exact_alarms_off, onAllowExactAlarms)
}

@Composable
private fun Hint(
    text: Int,
    onAllow: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(text), color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onAllow) { Text(stringResource(R.string.allow)) }
    }
}

@Preview(showBackground = true)
@Composable
private fun PermissionHintsPreview() {
    MyosotisTheme {
        Column { PermissionHints(Permissions(notifications = false, exactAlarms = false), {}, {}) }
    }
}
