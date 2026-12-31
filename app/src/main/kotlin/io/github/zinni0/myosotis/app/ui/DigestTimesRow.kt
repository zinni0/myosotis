package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.format.formatTime
import io.github.zinni0.myosotis.core.Digest
import io.github.zinni0.myosotis.core.DigestTimes

/** Uhrzeiten des Tagesplans, antippen zum Ändern. */
@Composable
fun DigestTimesRow(
    times: DigestTimes,
    onChange: (DigestTimes) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<Digest?>(null) }
    FlowRow(Modifier.padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.digest_times), Modifier.align(Alignment.CenterVertically))
        TextButton(onClick = { editing = Digest.MORNING }) {
            Text(stringResource(R.string.morning_at, formatTime(times.morning)))
        }
        TextButton(onClick = { editing = Digest.EVENING }) {
            Text(stringResource(R.string.evening_at, formatTime(times.evening)))
        }
    }
    val digest = editing ?: return
    val current = if (digest == Digest.MORNING) times.morning else times.evening
    TimeDialog(current, onClose = { editing = null }) {
        onChange(if (digest == Digest.MORNING) times.copy(morning = it) else times.copy(evening = it))
    }
}
