package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zinni0.myosotis.app.DaySummary
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.TodayList
import io.github.zinni0.myosotis.app.ringSize
import io.github.zinni0.myosotis.app.summary

/** Fortschritt des Tages als Ring und in Worten. */
@Composable
fun SummaryTile(list: TodayList) {
    Card(
        modifier = Modifier.fillMaxWidth().lifted(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProgressRing(list)
            Column {
                val title =
                    if (list.summary == DaySummary.Nothing) {
                        stringResource(R.string.summary_nothing)
                    } else {
                        stringResource(R.string.progress, list.doneToday, list.total)
                    }
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                Text(
                    detail(list.summary),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun detail(summary: DaySummary): String =
    when (summary) {
        DaySummary.Nothing -> {
            stringResource(R.string.summary_nothing_detail)
        }

        DaySummary.AllDone -> {
            stringResource(R.string.summary_all_done)
        }

        is DaySummary.Open -> {
            if (summary.overdue == 0) {
                stringResource(R.string.summary_open, summary.open)
            } else {
                stringResource(R.string.summary_open_overdue, summary.open, summary.overdue)
            }
        }
    }

/** Richtet sich nach der gemessenen Zahl, auch bei großer Schrift. Die Worte daneben sagen dasselbe. */
@Composable
private fun ProgressRing(list: TodayList) {
    val text = "${list.doneToday}/${list.total}"
    val style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
    val width = rememberTextMeasurer().measure(text, style, softWrap = false).size.width
    val size = ringSize(with(LocalDensity.current) { width.toDp() }.value).dp
    Box(Modifier.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { list.progress },
            modifier = Modifier.size(size),
            strokeWidth = 8.dp,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            strokeCap = StrokeCap.Butt,
            gapSize = 0.dp,
        )
        Text(text, style = style, maxLines = 1, softWrap = false)
    }
}
