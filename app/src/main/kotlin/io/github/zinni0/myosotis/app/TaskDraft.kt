package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.DueDate
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.Repeat
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit
import io.github.zinni0.myosotis.core.Rhythm
import io.github.zinni0.myosotis.core.Subtask
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.reschedule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

private val ALL_DAYS = DayOfWeek.entries.toSet()

/** Eingaben des Editors, noch ungeprüft. */
data class TaskDraft(
    val remindFrom: DueDate,
    val title: String = "",
    val notes: String = "",
    val priority: Priority = Priority.NORMAL,
    val days: Set<DayOfWeek> = ALL_DAYS,
    val deadline: DueDate? = null,
    val repeat: RepeatDraft? = null,
    val subtasks: List<SubtaskDraft> = emptyList(),
    /** Keine Eingabe: die letzte Erledigung, als die Daten gelesen wurden. */
    val doneAt: Instant? = null,
)

enum class SubtaskKind { WITH_TASK, OWN_RHYTHM, ONCE }

data class SubtaskDraft(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val kind: SubtaskKind = SubtaskKind.WITH_TASK,
    val interval: String = "1",
    val unit: RepeatUnit = RepeatUnit.WEEKS,
    val early: Boolean = true,
)

data class RepeatDraft(
    val interval: String = "1",
    val unit: RepeatUnit = RepeatUnit.WEEKS,
    val basis: RepeatBasis = RepeatBasis.SCHEDULED,
)

enum class DraftError {
    TITLE_MISSING,
    DEADLINE_BEFORE_REMIND_FROM,
    INTERVAL_INVALID,
    DAYS_MISSING,
    SUBTASK_INTERVAL_INVALID,
}

fun newDraft(today: LocalDate) = TaskDraft(remindFrom = DueDate(today))

fun Task.toDraft() =
    TaskDraft(
        remindFrom = remindFrom,
        title = title,
        notes = notes,
        priority = priority,
        days = days.ifEmpty { ALL_DAYS },
        deadline = deadline,
        repeat = repeat?.let { RepeatDraft(it.interval.toString(), it.unit, it.basis) },
        subtasks = subtasks.map { it.toDraft() },
        doneAt = doneAt,
    )

private fun Subtask.toDraft(): SubtaskDraft {
    val kind =
        when {
            once -> SubtaskKind.ONCE
            rhythm != null -> SubtaskKind.OWN_RHYTHM
            else -> SubtaskKind.WITH_TASK
        }
    val draft = SubtaskDraft(id = id, title = title, kind = kind, early = early)
    return rhythm?.let { draft.copy(interval = it.interval.toString(), unit = it.unit) } ?: draft
}

fun TaskDraft.errors(): Set<DraftError> =
    setOfNotNull(
        DraftError.TITLE_MISSING.takeIf { title.isBlank() },
        DraftError.DEADLINE_BEFORE_REMIND_FROM.takeIf { deadline != null && startsAfter(deadline) },
        DraftError.INTERVAL_INVALID.takeIf { repeat != null && repeat.parsedInterval() == null },
        DraftError.DAYS_MISSING.takeIf { days.isEmpty() },
        DraftError.SUBTASK_INTERVAL_INVALID.takeIf { subtasks.any { it.hasInvalidInterval() } },
    )

/** Ohne Uhrzeit beginnt `remindFrom` am Anfang des Tages, die `deadline` endet an seinem Ende. */
private fun TaskDraft.startsAfter(end: DueDate): Boolean =
    remindFrom.date.atTime(remindFrom.time ?: LocalTime.MIN) > end.date.atTime(end.time ?: LocalTime.MAX)

private fun RepeatDraft.parsedInterval(): Int? = parseInterval(interval)

private fun parseInterval(text: String): Int? = text.toIntOrNull()?.takeIf { it in 1..Repeat.MAX_INTERVAL }

private fun SubtaskDraft.hasInvalidInterval() =
    title.isNotBlank() && kind == SubtaskKind.OWN_RHYTHM && parseInterval(interval) == null

/** Ohne Titel fällt ein Unterpunkt weg. Wechselt die Art, gilt der alte Haken nicht mehr. */
private fun TaskDraft.storedSubtasks(
    existing: List<Subtask>,
    at: Instant,
): List<Subtask> =
    subtasks.filter { it.title.isNotBlank() }.map { draft ->
        val old = existing.find { it.id == draft.id } ?: Subtask(id = draft.id, title = draft.title, addedAt = at)
        val rhythm =
            if (draft.kind == SubtaskKind.OWN_RHYTHM) {
                Rhythm(requireNotNull(parseInterval(draft.interval)), draft.unit)
            } else {
                null
            }
        val edited =
            old.copy(
                title = draft.title.trim(),
                rhythm = rhythm,
                once = draft.kind == SubtaskKind.ONCE,
                early = draft.early,
            )
        val sameKind = (old.rhythm == null) == (rhythm == null) && old.once == edited.once
        if (sameKind) edited else edited.copy(doneAt = null, dueSince = null, missed = 0)
    }

private fun RepeatDraft.toRepeat(monthDay: Int? = null) =
    Repeat(requireNotNull(parsedInterval()), unit, basis, monthDay)

/** Alle Tage werden nicht gespeichert. Sortiert, damit die Datei ruhig bleibt. */
private fun TaskDraft.storedDays(): Set<DayOfWeek> = if (days == ALL_DAYS) emptySet() else days.toSortedSet()

/** Nur für fehlerfreie Eingaben, siehe [errors]. */
fun TaskDraft.createTask(at: Instant) =
    Task(
        title = title.trim(),
        notes = notes,
        priority = priority,
        days = storedDays(),
        remindFrom = remindFrom,
        deadline = deadline,
        repeat = repeat?.toRepeat(),
        subtasks = storedSubtasks(emptyList(), at),
        updatedAt = at,
    )

/** Die Daten ändert nur [reschedule], damit Aufschübe protokolliert werden. */
fun Task.edit(
    draft: TaskDraft,
    at: Instant,
): Task {
    // Der gemerkte Monatstag gilt nicht mehr, wenn die Daten von Hand verlegt werden.
    val sameDates = draft.remindFrom == remindFrom && draft.deadline == deadline
    val edited =
        copy(
            title = draft.title.trim(),
            notes = draft.notes,
            priority = draft.priority,
            days = draft.storedDays(),
            repeat = draft.repeat?.toRepeat(repeat?.monthDay.takeIf { sameDates }),
            subtasks = draft.storedSubtasks(subtasks, at),
            // Bei Wiederholungen ist doneAt nur die letzte Erledigung, ohne sie hieße es "erledigt".
            doneAt = doneAt.takeUnless { repeat != null && draft.repeat == null },
        )
    val stamped = if (edited == this) this else edited.copy(updatedAt = at)
    // Von Hand verlegte Daten darf "Rückgängig" nicht wieder überschreiben.
    val sameRound = sameDates && edited.repeat == repeat && edited.subtasks == subtasks
    val kept = if (sameRound) stamped else stamped.copy(undo = null)
    return kept.reschedule(at, draft.remindFrom, draft.deadline)
}
