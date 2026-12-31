package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.DueDate
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.Repeat
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.reschedule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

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
)

data class RepeatDraft(
    val interval: String = "1",
    val unit: RepeatUnit = RepeatUnit.WEEKS,
    val basis: RepeatBasis = RepeatBasis.SCHEDULED,
)

enum class DraftError { TITLE_MISSING, DEADLINE_BEFORE_REMIND_FROM, INTERVAL_INVALID, DAYS_MISSING }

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
    )

fun TaskDraft.errors(): Set<DraftError> =
    setOfNotNull(
        DraftError.TITLE_MISSING.takeIf { title.isBlank() },
        DraftError.DEADLINE_BEFORE_REMIND_FROM.takeIf { deadline != null && startsAfter(deadline) },
        DraftError.INTERVAL_INVALID.takeIf { repeat != null && repeat.parsedInterval() == null },
        DraftError.DAYS_MISSING.takeIf { days.isEmpty() },
    )

/** Ohne Uhrzeit beginnt `remindFrom` am Anfang des Tages, die `deadline` endet an seinem Ende. */
private fun TaskDraft.startsAfter(end: DueDate): Boolean =
    remindFrom.date.atTime(remindFrom.time ?: LocalTime.MIN) > end.date.atTime(end.time ?: LocalTime.MAX)

private fun RepeatDraft.parsedInterval(): Int? = interval.toIntOrNull()?.takeIf { it in 1..Repeat.MAX_INTERVAL }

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
            // Bei Wiederholungen ist doneAt nur die letzte Erledigung, ohne sie hieße es "erledigt".
            doneAt = doneAt.takeUnless { repeat != null && draft.repeat == null },
        )
    val stamped = if (edited == this) this else edited.copy(updatedAt = at)
    // Von Hand verlegte Daten darf "Rückgängig" nicht wieder überschreiben.
    val kept = if (sameDates && edited.repeat == repeat) stamped else stamped.copy(undo = null)
    return kept.reschedule(at, draft.remindFrom, draft.deadline)
}
