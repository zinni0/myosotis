package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.reminders.ReminderScheduling
import io.github.zinni0.myosotis.core.DigestTimes
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.daysOpen
import io.github.zinni0.myosotis.core.firstPossibleDayFrom
import io.github.zinni0.myosotis.core.isOpen
import io.github.zinni0.myosotis.core.isOverdue
import io.github.zinni0.myosotis.core.isPossibleOn
import io.github.zinni0.myosotis.core.postponementCount
import io.github.zinni0.myosotis.core.startDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

enum class Problem { UNREADABLE, SAVE_FAILED, DIGEST_TIMES }

/** [id] ist `null` bei einer neuen Aufgabe. */
data class Editor(
    val id: String?,
    val draft: TaskDraft,
    val showErrors: Boolean = false,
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
) {
    private val mutableState =
        MutableStateFlow(
            UiState(editor = memory.editor, weeks = setting.weeks ?: DEFAULT_WEEKS, digestTimes = digest.times),
        )
    val state: StateFlow<UiState> = mutableState.asStateFlow()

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

    fun add() = open(Editor(null, newDraft(now().atZone(zone()).toLocalDate())))

    fun edit(id: String) {
        val task = state.value.tasks.find { it.id == id } ?: return
        open(Editor(id, task.toDraft()))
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
        } else if (write(editor.id) { it.save(editor.id, editor.draft, now()) }) {
            close()
        }
    }

    fun delete() {
        val id = state.value.editor?.id ?: return
        if (write(id) { it.delete(id, now()) }) close()
    }

    fun complete(id: String) {
        write(id) { it.complete(id, now(), zone()) }
    }

    fun skipToday(id: String) {
        // Nicht der angezeigte Tag, die App kann über Mitternacht offen gewesen sein.
        val at = now()
        write(id) { it.skipToday(id, at, at.atZone(zone()).toLocalDate()) }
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
