package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.reminders.ReminderScheduling
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.Subtask
import io.github.zinni0.myosotis.core.SubtaskState
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.canCheck
import io.github.zinni0.myosotis.core.daysOpen
import io.github.zinni0.myosotis.core.dueAgain
import io.github.zinni0.myosotis.core.firstPossibleDayFrom
import io.github.zinni0.myosotis.core.isOpen
import io.github.zinni0.myosotis.core.isOverdue
import io.github.zinni0.myosotis.core.isPossibleOn
import io.github.zinni0.myosotis.core.missedRounds
import io.github.zinni0.myosotis.core.postponementCount
import io.github.zinni0.myosotis.core.startDate
import io.github.zinni0.myosotis.core.stateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

enum class Problem { UNREADABLE, SAVE_FAILED, DIGEST_TIMES }

enum class UndoKind { DONE, SKIPPED, CHECKED }

/** Ein Unterpunkt, wie er in der Liste steht. [again] ist sein nächster Termin, falls er noch nicht dran ist. */
data class SubtaskLine(
    val subtask: Subtask,
    val state: SubtaskState,
    val canCheck: Boolean,
    val again: LocalDate?,
    val missed: Int = 0,
)

/** Angebot, die eben ausgeführte Aktion zurückzunehmen. */
data class UndoOffer(
    val taskId: String,
    val title: String,
    val updatedAt: Instant,
    val kind: UndoKind,
)

/** [id] ist `null` bei einer neuen Aufgabe. */
data class Editor(
    val id: String?,
    val draft: TaskDraft,
    val showErrors: Boolean = false,
    /** Stand beim Öffnen, `null` bei einer neuen Aufgabe. */
    val original: TaskDraft? = null,
)

/** Der offene Dialog für die Zugangsdaten, ohne die Eingaben. */
data class CredentialEntry(
    val saving: Boolean = false,
    val problem: CredentialProblem? = null,
)

/** Zur Auswahl stehende Zeiträume für die Zahl der Aufschübe. */
val WEEK_CHOICES = listOf(1, 2, 4, 8, 12)

private const val DEFAULT_WEEKS = 4

/** Merkt sich den gewählten Zeitraum über das Beenden der App hinaus. */
interface WeeksSetting {
    var weeks: Int?
}

/** [now] ist der Stand, ab dem die Aufschübe rückwärts gezählt werden. */
data class UiState(
    val tasks: List<Task> = emptyList(),
    val problem: Problem? = null,
    val editor: Editor? = null,
    val weeks: Int = DEFAULT_WEEKS,
    val now: Instant = Instant.EPOCH,
    val digestTimes: DigestTimes = DigestTimes(),
    val today: LocalDate = LocalDate.MIN,
    val time: LocalTime = LocalTime.MIN,
    val zone: ZoneId = ZoneOffset.UTC,
    val undoOffer: UndoOffer? = null,
    /** `null`, solange noch nicht nachgesehen wurde. */
    val sync: SyncSetup? = null,
    /** Getrennt von [problem], sonst verschwände etwa die Meldung zur unlesbaren Datei. */
    val syncRemoveFailed: Boolean = false,
    /** Hier statt im Dialog, damit Drehen während des Speicherns das Ergebnis nicht verliert. */
    val credentialEntry: CredentialEntry? = null,
    val syncReport: SyncReport = SyncReport(),
) {
    val todayList: TodayList get() = todayList(tasks, today.atTime(time), zone)

    /** "Heute nicht" gibt es nur für das, was heute dran und möglich ist. */
    fun canSkip(task: Task): Boolean = task.isOpen && task.startDate <= today && task.isPossibleOn(today)

    /** Der nächste Tag, an dem eine heute nicht anstehende Aufgabe dran ist, sonst `null`. */
    fun startsOn(task: Task): LocalDate? {
        if (!task.isOpen) return null
        return task.firstPossibleDayFrom(maxOf(today, task.startDate)).takeIf { it > today }
    }

    fun isOverdue(task: Task): Boolean = task.isOverdue(today.atTime(time))

    /** Erledigtes liegt nicht mehr. */
    fun daysOpen(task: Task): Int = if (task.isOpen) task.daysOpen(today) else 0

    fun subtaskLines(task: Task): List<SubtaskLine> =
        task.subtasks.map {
            val state = task.stateOf(it, today, zone)
            val again = it.dueAgain(zone).takeIf { _ -> state == SubtaskState.AHEAD }
            SubtaskLine(it, state, task.canCheck(it, today, zone), again, task.missedRounds(it, today, zone))
        }

    fun missedRounds(task: Task): Int = task.missedRounds(today)

    fun postponements(task: Task): Int = task.postponementCount(weeks, now)
}

/** Zustand der Oberfläche und was die Bedienung daran ändert. */
class AppModel(
    private val repository: TaskRepository,
    private val now: () -> Instant,
    private val zone: () -> ZoneId,
    private val reminders: ReminderScheduling,
    private val setting: WeeksSetting,
    private val memory: EditorMemory,
    private val digest: DigestSetting,
    private val credentials: CredentialStore,
    private val syncing: Syncing,
    private val scheduler: SyncScheduler,
    /** Lebt länger als die Oberfläche, Speichern und Entfernen laufen darin zu Ende. */
    private val scope: CoroutineScope,
) {
    private val mutableState =
        MutableStateFlow(
            UiState(editor = memory.editor, weeks = setting.weeks ?: DEFAULT_WEEKS, digestTimes = digest.times),
        )
    val state: StateFlow<UiState> = mutableState.asStateFlow()

    /** Nacheinander, damit kein älterer Stand des Abgleichs einen neueren überschreibt. */
    private val syncMutex = Mutex()

    init {
        var revision = syncing.report.value.revision
        scope.launch {
            syncing.report.collect { report ->
                mutableState.update { it.copy(syncReport = report) }
                if (report.revision != revision) {
                    revision = report.revision
                    show(repository.read())
                }
            }
        }
    }

    /** Beim Öffnen der App. */
    fun startSync() {
        scheduler.hourly()
        scheduler.soon()
    }

    /** Sofort, das Ergebnis steht in [UiState.syncReport]. */
    fun syncNow() {
        syncing.start()
    }

    /** Nur bei beschädigtem Stand angeboten. Lokale Aufgaben und die Datei im Repo bleiben. */
    fun resetSyncState() {
        syncing.startWithoutCommonState()
    }

    fun refresh() {
        if (show(repository.read())) reminders.replan(now())
    }

    fun selectWeeks(weeks: Int) {
        setting.weeks = weeks
        mutableState.update { it.copy(weeks = weeks) }
    }

    fun selectDigestTimes(times: DigestTimes) {
        if (!times.isValid) {
            mutableState.update { it.copy(problem = Problem.DIGEST_TIMES) }
            return
        }
        digest.times = times
        mutableState.update { it.copy(digestTimes = times) }
        refresh()
    }

    /** Keystore und Ablage blockieren, die Zugriffe darauf laufen deshalb im Hintergrund. */
    suspend fun loadSync() = onSync { showSync() }

    fun enterCredentials() = mutableState.update { it.copy(credentialEntry = it.credentialEntry ?: CredentialEntry()) }

    /** Während des Speicherns bliebe sonst eine Fehlermeldung ungesehen. */
    fun cancelCredentials() =
        mutableState.update { if (it.credentialEntry?.saving == true) it else it.copy(credentialEntry = null) }

    /** Die Eingaben kommen nie in den Zustand. `null` heißt gespeichert. */
    fun setUpSync(
        token: String,
        password: String,
        repeated: String,
    ): Deferred<CredentialProblem?> {
        mutableState.update { it.copy(credentialEntry = CredentialEntry(saving = true)) }
        return scope.async {
            onSync {
                val problem = credentials.save(token, password, repeated)
                showSync(removeFailed = false.takeIf { problem == null })
                if (problem == null) {
                    syncing.reset()
                    syncNow()
                }
                mutableState.update { state ->
                    state.copy(credentialEntry = problem?.let { CredentialEntry(problem = it) })
                }
                problem
            }
        }
    }

    fun removeSync(): Job =
        scope.launch {
            onSync {
                val removed = credentials.remove()
                if (removed) syncing.reset()
                showSync(removeFailed = !removed)
            }
        }

    private suspend fun <T> onSync(action: () -> T): T = syncMutex.withLock { withContext(Dispatchers.IO) { action() } }

    private fun showSync(removeFailed: Boolean? = null) {
        val setup = credentials.setup()
        mutableState.update { it.copy(sync = setup, syncRemoveFailed = removeFailed ?: it.syncRemoveFailed) }
    }

    fun add() = open(Editor(null, newDraft(now().atZone(zone()).toLocalDate())))

    fun edit(id: String) {
        val task = state.value.tasks.find { it.id == id } ?: return
        val draft = task.toDraft()
        open(Editor(id, draft, original = draft))
    }

    fun change(draft: TaskDraft) {
        val editor = state.value.editor ?: return
        open(editor.copy(draft = draft))
    }

    fun close() = open(null)

    fun save() {
        val editor = state.value.editor ?: return
        if (editor.draft.errors().isNotEmpty()) {
            open(editor.copy(showErrors = true))
        } else if (write(editor.id) { it.save(editor.id, editor.draft, now(), editor.original) }) {
            close()
        }
    }

    fun delete() {
        val id = state.value.editor?.id ?: return
        if (write(id) { it.delete(id, now()) }) close()
    }

    fun complete(id: String) = offeringUndo(id, UndoKind.DONE) { it.complete(id, now(), zone()) }

    fun skipToday(id: String) {
        // Nicht der angezeigte Tag, die App kann über Mitternacht offen gewesen sein.
        val at = now()
        offeringUndo(id, UndoKind.SKIPPED) { it.skipToday(id, at, at.atZone(zone()).toLocalDate()) }
    }

    fun checkSubtask(
        id: String,
        subtaskId: String,
    ) {
        val title =
            state.value.tasks
                .find { it.id == id }
                ?.subtasks
                ?.find { it.id == subtaskId }
                ?.title ?: return
        offeringUndo(id, UndoKind.CHECKED, title) { it.checkSubtask(id, subtaskId, now(), zone()) }
    }

    fun uncheckSubtask(
        id: String,
        subtaskId: String,
    ) {
        write(null) { it.uncheckSubtask(id, subtaskId, now()) }
    }

    fun addSubtask(
        id: String,
        title: String,
    ) {
        write(null) { it.addSubtask(id, title, now()) }
    }

    /** Aus der Meldung direkt nach der Aktion. */
    fun undo(offer: UndoOffer) {
        write(null) { it.undo(offer.taskId, offer.updatedAt, now()) }
    }

    /** Später, etwa über den Haken unter "Erledigt". */
    fun reopen(task: Task) {
        write(null) { it.reopen(task.id, task.doneAt, now()) }
    }

    fun undoSkip(task: Task) {
        write(null) { it.undo(task.id, task.updatedAt, now()) }
    }

    fun dismissUndo(offer: UndoOffer) =
        mutableState.update {
            if (it.undoOffer ==
                offer
            ) {
                it.copy(undoOffer = null)
            } else {
                it
            }
        }

    private fun offeringUndo(
        id: String,
        kind: UndoKind,
        subtaskTitle: String? = null,
        change: (List<Task>) -> List<Task>,
    ) {
        val before = state.value.tasks.find { it.id == id }
        // Ein einzelner Haken lässt die Erinnerung der Aufgabe bestehen.
        if (!write(id.takeUnless { kind == UndoKind.CHECKED }, change)) return
        val after = state.value.tasks.find { it.id == id } ?: return
        if (after == before) return
        // Hat der Haken die Runde erledigt, sagt die Meldung das.
        val completed = kind == UndoKind.CHECKED && after.doneAt != before?.doneAt
        if (completed) {
            reminders.dismiss(id)
            reminders.replan(now())
        }
        val offer =
            if (completed || subtaskTitle == null) {
                UndoOffer(id, after.title, after.updatedAt, if (completed) UndoKind.DONE else kind)
            } else {
                UndoOffer(id, subtaskTitle, after.updatedAt, kind)
            }
        mutableState.update { it.copy(undoOffer = offer) }
    }

    private fun open(editor: Editor?) {
        memory.editor = editor
        mutableState.update { it.copy(editor = editor) }
    }

    /** Eine Benachrichtigung zur geänderten Aufgabe [id] ist veraltet. */
    private fun write(
        id: String?,
        change: (List<Task>) -> List<Task>,
    ): Boolean {
        val saved = show(repository.update(change))
        if (saved) {
            id?.let(reminders::dismiss)
            reminders.replan(now())
            scheduler.soon()
        }
        return saved
    }

    private fun show(result: StoreResult): Boolean {
        mutableState.update {
            val state = it.atCurrentTime()
            when (result) {
                is StoreResult.Success -> {
                    state.copy(tasks = result.tasks.visible(state.today), problem = null)
                }

                // Der Editor bleibt offen, ein Lesefehler kann vorübergehend sein.
                StoreResult.Unreadable -> {
                    state.copy(tasks = emptyList(), problem = Problem.UNREADABLE)
                }

                StoreResult.SaveFailed -> {
                    state.copy(problem = Problem.SAVE_FAILED)
                }
            }
        }
        return result is StoreResult.Success
    }

    private fun UiState.atCurrentTime(): UiState {
        val instant = now()
        val local = instant.atZone(zone()).toLocalDateTime()
        return copy(now = instant, today = local.toLocalDate(), time = local.toLocalTime(), zone = zone())
    }
}
