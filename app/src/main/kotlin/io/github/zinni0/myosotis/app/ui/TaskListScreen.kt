package io.github.zinni0.myosotis.app.ui

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zinni0.myosotis.app.FOLD_MILLIS
import io.github.zinni0.myosotis.app.Problem
import io.github.zinni0.myosotis.app.R
import io.github.zinni0.myosotis.app.UiState
import io.github.zinni0.myosotis.app.UndoKind
import io.github.zinni0.myosotis.app.UndoOffer
import io.github.zinni0.myosotis.app.chevronDegrees
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.Task
import kotlinx.coroutines.delay

class ListActions(
    val add: () -> Unit = {},
    val edit: (String) -> Unit = {},
    val done: (String) -> Unit = {},
    val skip: (String) -> Unit = {},
    val reopen: (Task) -> Unit = {},
    val undoSkip: (Task) -> Unit = {},
    val undo: (UndoOffer) -> Unit = {},
    val undoShown: (UndoOffer) -> Unit = {},
    val checkSubtask: (String, String) -> Unit = { _, _ -> },
    val uncheckSubtask: (String, String) -> Unit = { _, _ -> },
    val addSubtask: (String, String) -> Unit = { _, _ -> },
    val weeks: (Int) -> Unit = {},
    val digestTimes: (DigestTimes) -> Unit = {},
    val sync: SyncActions = SyncActions(),
)

// Unten bleibt Platz, damit der Plus-Knopf die letzte Zeile nicht verdeckt.
private val LIST_PADDING = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 88.dp)

@Composable
fun TaskListScreen(
    state: UiState,
    actions: ListActions,
    hints: @Composable () -> Unit = {},
) {
    var settings by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    UndoSnackbar(state.undoOffer, snackbar, actions)
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        // Auch Kameraausschnitte freihalten, nicht nur die Leisten.
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = { if (state.problem != Problem.UNREADABLE) AddButton(actions.add) },
    ) { padding ->
        // Die Liste endet über der Tastatur, sonst läge das Eingabefeld darunter.
        val modifier = Modifier.padding(padding).consumeWindowInsets(padding).imePadding()
        TodayContent(state, actions, hints, { settings = true }, modifier)
    }
    if (settings) SettingsDialog(state, actions) { settings = false }
}

/** Weicht der Tastatur, sonst läge er über dem Eingabefeld. */
@Composable
private fun AddButton(onAdd: () -> Unit) {
    if (WindowInsets.ime.getBottom(LocalDensity.current) > 0) return
    FloatingActionButton(
        onClick = onAdd,
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.background,
    ) {
        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_task))
    }
}

@Composable
private fun UndoSnackbar(
    offer: UndoOffer?,
    host: SnackbarHostState,
    actions: ListActions,
) {
    if (offer == null) return
    val text =
        when (offer.kind) {
            UndoKind.DONE -> R.string.undo_done
            UndoKind.SKIPPED -> R.string.undo_skipped
            UndoKind.CHECKED -> R.string.undo_checked
        }
    val message = stringResource(text, offer.title)
    val label = stringResource(R.string.undo)
    LaunchedEffect(offer) {
        val result = host.showSnackbar(message, label, duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) actions.undo(offer)
        actions.undoShown(offer)
    }
}

@Composable
private fun TodayContent(
    state: UiState,
    actions: ListActions,
    hints: @Composable () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier,
) {
    var showRest by rememberSaveable { mutableStateOf(false) }
    var showLater by rememberSaveable { mutableStateOf(false) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    // Nur beim Auf- und Zuklappen gleiten Zeilen, sonst hinkten sie wachsenden Kacheln hinterher.
    var folding by remember { mutableStateOf(false) }
    LaunchedEffect(showRest, showLater, showDone) {
        delay(FOLD_MILLIS.toLong())
        folding = false
    }
    val toggle = { change: () -> Unit ->
        folding = true
        change()
    }
    val list = state.todayList
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = LIST_PADDING,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Feste Schlüssel, damit Einträge beim Klappen darunter wiedererkannt werden.
        item(key = "top") { Top(state, hints, onSettings) }
        // Dass für heute nichts offen ist, sagt schon die Kachel.
        if (state.problem != Problem.UNREADABLE && state.tasks.isEmpty()) {
            item(key = "empty") { Hint(R.string.no_tasks) }
        }
        val rows = Rows(this, state, actions) { folding }
        rows.section(R.string.overdue, list.overdue)
        rows.section(R.string.today, list.today)
        rows.folded(R.string.rest_section, list.rest, showRest) { toggle { showRest = !showRest } }
        rows.folded(R.string.later_section, list.later, showLater) { toggle { showLater = !showLater } }
        rows.folded(R.string.done_section, list.done, showDone, checked = true) {
            toggle { showDone = !showDone }
        }
    }
}

/** Ein Eintrag, so entstehen ohne Meldung und Hinweise keine leeren Abstände. */
@Composable
private fun Top(
    state: UiState,
    hints: @Composable () -> Unit,
    onSettings: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TodayHeader(state.today, onSettings)
        // Bei unlesbarer Datei wäre "Nichts für heute" falsch.
        if (state.problem != Problem.UNREADABLE) SummaryTile(state.todayList)
        ProblemText(state.problem)
        hints()
    }
}

/** Fügt Abschnitte mit ihren Zeilen in die Liste ein. */
private class Rows(
    private val scope: LazyListScope,
    private val state: UiState,
    private val actions: ListActions,
    private val folding: () -> Boolean,
) {
    fun section(
        title: Int,
        tasks: List<Task>,
    ) {
        if (tasks.isEmpty()) return
        scope.item(key = titleKey(title)) { Moving { SectionTitle(stringResource(title)) } }
        rows(title, tasks, checked = false)
    }

    /** Eingeklappt, mit Anzahl. */
    fun folded(
        title: Int,
        tasks: List<Task>,
        open: Boolean,
        checked: Boolean = false,
        onToggle: () -> Unit,
    ) {
        if (tasks.isEmpty()) return
        scope.item(key = titleKey(title)) {
            Moving {
                FoldTitle(
                    stringResource(R.string.section_count, stringResource(title), tasks.size),
                    open,
                    onToggle,
                )
            }
        }
        if (open) rows(title, tasks, checked, fadeOut = true)
    }

    /** Heute Erledigtes kann zugleich unter "Später" stehen, der Schlüssel nennt deshalb den Abschnitt. */
    private fun rows(
        section: Int,
        tasks: List<Task>,
        checked: Boolean,
        fadeOut: Boolean = false,
    ) = scope.items(tasks, key = { "$section-${it.id}" }) {
        Moving(fadeOut) { TaskRow(it, state, checked, actions) }
    }

    private fun titleKey(section: Int) = "title-$section"

    /** [fadeOut] gilt schon vorher, eine entfernte Zeile wird nicht neu zusammengesetzt. */
    @Composable
    private fun LazyItemScope.Moving(
        fadeOut: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        val moving = folding()
        val modifier =
            Modifier.animateItem(
                fadeInSpec = if (moving) tween(FOLD_MILLIS) else null,
                placementSpec = if (moving) tween(FOLD_MILLIS) else null,
                fadeOutSpec = if (fadeOut) tween(FOLD_MILLIS) else null,
            )
        Box(modifier) { content() }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
    )
}

@Composable
private fun FoldTitle(
    title: String,
    open: Boolean,
    onToggle: () -> Unit,
) {
    val description = stringResource(if (open) R.string.expanded else R.string.collapsed)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = description }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
        Chevron(open)
    }
}

/** Nur Zierde, den Zustand sagt die Zeile an. */
@Composable
private fun Chevron(open: Boolean) {
    val degrees by animateFloatAsState(chevronDegrees(open), tween(FOLD_MILLIS), label = "chevron")
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(28.dp).background(accent.copy(alpha = 0.12f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(16.dp).rotate(degrees), tint = accent)
    }
}

@Composable
private fun Hint(text: Int) {
    Text(stringResource(text), Modifier.padding(4.dp))
}

@Composable
fun ProblemText(problem: Problem?) {
    if (problem == null) return
    val text =
        when (problem) {
            Problem.UNREADABLE -> R.string.problem_unreadable
            Problem.SAVE_FAILED -> R.string.problem_save_failed
            Problem.DIGEST_TIMES -> R.string.problem_digest_times
        }
    ErrorText(stringResource(text), Modifier.padding(4.dp))
}

/** Wird vorgelesen, sobald die Meldung erscheint. */
@Composable
fun ErrorText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
    )
}

@Preview(showBackground = true, heightDp = 900)
@Preview(showBackground = true, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TaskListPreview() {
    MyosotisTheme {
        TaskListScreen(SampleData.state, ListActions())
    }
}

@Preview(showBackground = true)
@Composable
private fun UnreadablePreview() {
    MyosotisTheme {
        TaskListScreen(UiState(problem = Problem.UNREADABLE), ListActions())
    }
}
