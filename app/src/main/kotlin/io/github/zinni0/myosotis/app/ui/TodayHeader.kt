package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.format.formatDayHeading
import java.time.LocalDate

/** "Heute" mit Datum und dem Weg zu den Einstellungen. */
@Composable
fun TodayHeader(
    date: LocalDate,
    onSettings: () -> Unit,
) {
    // In einer Zeile nebeneinander, so verdeckt der Zweig auch bei großer Schrift nichts.
    Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.today),
                Modifier.semantics { heading() },
                style =
                    MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1).sp,
                    ),
            )
            Text(
                formatDayHeading(date),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Nur Zierde.
        Image(painterResource(R.drawable.sprig), contentDescription = null)
        IconButton(onClick = onSettings) {
            Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
        }
    }
}
