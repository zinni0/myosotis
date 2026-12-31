package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.TodayList
import io.github.zinni0.myosotis.app.format.formatDayHeading
import java.time.LocalDate

/** "Heute" mit Datum, Fortschritt und dem Weg zu den Einstellungen. */
@Composable
fun TodayHeader(
    date: LocalDate,
    list: TodayList,
    onSettings: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.today),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
            )
            // Die gelbe Mitte der Blüte, nur Zierde.
            Box(Modifier.padding(start = 8.dp).size(10.dp).background(Color(DECO_YELLOW), CircleShape))
            Box(Modifier.weight(1f))
            IconButton(onClick = onSettings) {
                Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
            }
        }
        Text(formatDayHeading(date), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.progress, list.doneToday, list.total))
        LinearProgressIndicator(
            progress = { list.progress },
            modifier = Modifier.fillMaxWidth(),
            // Ohne den Endpunkt rechts.
            drawStopIndicator = {},
        )
    }
}
