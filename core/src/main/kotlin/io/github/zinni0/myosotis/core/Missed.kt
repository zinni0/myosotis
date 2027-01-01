package io.github.zinni0.myosotis.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** So viele Runden haben seit der offenen begonnen. Die Aufgabe steht trotzdem nur einmal da. */
fun Task.missedRounds(today: LocalDate): Int {
    if (!isOpen || repeat == null) return 0
    return roundsBegunSince(remindFrom.date, repeat.interval, repeat.unit, today)
}

/** Dasselbe für einen Unterpunkt, nach seinem Rhythmus oder mit den Runden der Aufgabe. Einmalige haben keine. */
fun Task.missedRounds(
    subtask: Subtask,
    today: LocalDate,
    zone: ZoneId,
): Int {
    if (!isOpen || subtask.once || stateOf(subtask, today, zone) == SubtaskState.CHECKED) return 0
    val rhythm = subtask.rhythm
    if (rhythm != null) {
        val start = subtask.dueAgain(zone) ?: subtask.dueSince ?: firstDue(subtask, zone)
        return subtask.missed + roundsBegunSince(start, rhythm.interval, rhythm.unit, today)
    }
    if (repeat == null) return 0
    val added = subtask.addedAt?.atZone(zone)?.toLocalDate() ?: remindFrom.date
    return subtask.missed + roundsBegunSince(remindFrom.date, repeat.interval, repeat.unit, today, after = added)
}

/** Runden nach [after], die auf denselben möglichen Tag fallen, zählen einmal. */
private fun Task.roundsBegunSince(
    start: LocalDate,
    interval: Int,
    unit: RepeatUnit,
    today: LocalDate,
    after: LocalDate = start,
): Int {
    val first = firstPossibleDayFrom(start)
    return generateSequence(1L) { it + 1 }
        .map { start.plus(it * interval, unit.chronoUnit) }
        .takeWhile { it <= today }
        .map { firstPossibleDayFrom(it) }
        .filter { it > first && it > after && it <= today }
        .distinct()
        .count()
}

/** Hält beim Abhaken fest, wie viele Runden ausgefallen waren. */
internal fun Task.recordMissed(
    at: Instant,
    count: Int,
    subtaskId: String? = null,
): Task = if (count == 0) this else copy(missed = missed + MissedRounds(at, count, subtaskId))
