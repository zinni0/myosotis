package io.github.zinni0.myosotis.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Erledigt die Aufgabe. Eine wiederkehrende Aufgabe rückt auf den nächsten Termin,
 * der Abstand zwischen `remindFrom` und `deadline` bleibt gleich.
 */
fun Task.complete(
    at: Instant,
    zone: ZoneId,
): Task {
    if (isDone || deletedAt != null) return this
    val completed = copy(doneAt = at, updatedAt = at, notBefore = null)
    val today = at.atZone(zone).toLocalDate()
    val result =
        if (repeat == null) {
            completed
        } else {
            completed
                .copy(subtasks = closeRound(today, zone))
                .recordMissed(at, missedRounds(today))
                .advance(repeat, today)
        }
    return result.remembering(this)
}

/** Maßgeblich ist die `deadline`, ohne sie `remindFrom`. */
private fun Task.advance(
    repeat: Repeat,
    completedOn: LocalDate,
): Task {
    val current = (deadline ?: remindFrom).date
    val next =
        when (repeat.basis) {
            RepeatBasis.SCHEDULED -> repeat.nextScheduled(current, completedOn)
            RepeatBasis.COMPLETION -> repeat.step(completedOn, 1)
        }
    val shift = ChronoUnit.DAYS.between(current, next)
    return copy(
        remindFrom = remindFrom.plusDays(shift),
        deadline = deadline?.plusDays(shift),
        repeat = repeat.copy(monthDay = repeat.anchorDay(current)),
    )
}

private fun DueDate.plusDays(days: Long) = copy(date = date.plusDays(days))

/** Erster Termin im Raster, der nach der Erledigung liegt, mindestens einen Schritt weiter. */
private fun Repeat.nextScheduled(
    current: LocalDate,
    completedOn: LocalDate,
): LocalDate =
    generateSequence(1L) { it + 1 }
        .map { scheduled(current, it) }
        .first { it > completedOn }

private fun Repeat.scheduled(
    current: LocalDate,
    steps: Long,
): LocalDate {
    val next = step(current, steps)
    val day = anchorDay(current) ?: return next
    return next.withDayOfMonth(minOf(day, next.lengthOfMonth()))
}

private fun Repeat.step(
    from: LocalDate,
    steps: Long,
): LocalDate = from.plus(interval * steps, unit.chronoUnit)

/**
 * Nur bei Monaten und Jahren ab Termin. Der gemerkte Tag gilt, solange das Datum
 * am Monatsende gekürzt ist. Sonst wurde es von Hand verlegt und zählt selbst.
 */
private fun Repeat.anchorDay(current: LocalDate): Int? {
    if (basis != RepeatBasis.SCHEDULED || unit < RepeatUnit.MONTHS) return null
    val shortened = current.dayOfMonth == current.lengthOfMonth()
    return if (shortened) maxOf(current.dayOfMonth, monthDay ?: 0) else current.dayOfMonth
}

internal val RepeatUnit.chronoUnit: ChronoUnit
    get() =
        when (this) {
            RepeatUnit.DAYS -> ChronoUnit.DAYS
            RepeatUnit.WEEKS -> ChronoUnit.WEEKS
            RepeatUnit.MONTHS -> ChronoUnit.MONTHS
            RepeatUnit.YEARS -> ChronoUnit.YEARS
        }
