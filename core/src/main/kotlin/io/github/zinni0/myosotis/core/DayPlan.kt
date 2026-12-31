package io.github.zinni0.myosotis.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** So viele Aufgaben hebt der Tagesplan höchstens hervor. */
const val HIGHLIGHT_LIMIT = 5

val Task.isOpen: Boolean get() = !isDone && deletedAt == null

/** Seit wie vielen Tagen die Aufgabe liegt, ab dem ersten möglichen Tag ab `remindFrom`. "Heute nicht" ändert das nicht. */
fun Task.daysOpen(today: LocalDate): Int =
    maxOf(0, ChronoUnit.DAYS.between(firstPossibleDayFrom(remindFrom.date), today)).toInt()

/**
 * Die `deadline` ist vorbei, ohne sie zählt ein verpasster Tag.
 * Eine `deadline` ohne Uhrzeit endet erst mit ihrem Tag.
 */
fun Task.isOverdue(now: LocalDateTime): Boolean {
    if (!isOpen) return false
    val deadline = deadline ?: return isPossibleOn(now.toLocalDate()) && daysOpen(now.toLocalDate()) > 0
    val end = lastDay(deadline.date, deadline.date)
    // Verschiebt sich das Ende auf einen späteren Tag, gilt dieser ganz.
    val time = deadline.time.takeIf { end == deadline.date } ?: LocalTime.MAX
    return end.atTime(time) < now
}

/** Liegt zwischen `remindFrom` und Fristende kein möglicher Tag, endet die Frist erst am ersten danach. */
private fun Task.lastDay(
    deadline: LocalDate,
    day: LocalDate,
): LocalDate = if (deadline < remindFrom.date) day else maxOf(day, firstPossibleDayFrom(remindFrom.date))

/** 0: heute oder überfällig, 1: bald fällig, 2: sonst. Zählt bis zum letzten möglichen Tag. */
private fun Task.deadlineRank(today: LocalDate): Int {
    val end = deadline?.date ?: return 2
    val left = ChronoUnit.DAYS.between(today, lastDay(end, lastPossibleDayUntil(end)))
    return when {
        left <= 0 -> 0
        left <= URGENT_DAYS -> 1
        else -> 2
    }
}

/**
 * Nach Handlungsbedarf: erst die Frist, dann die Stufe, dann wie lange es schon liegt.
 * Verpasstes zählt eine Stufe mehr, die gespeicherte ändert sich nicht.
 */
fun needOrder(today: LocalDate): Comparator<Task> =
    compareBy<Task> { it.deadlineRank(today) }
        .thenByDescending { it.priority.level + minOf(1, it.daysOpen(today)) }
        .thenByDescending { it.daysOpen(today) }
        .thenBy { it.deadline?.date ?: LocalDate.MAX }
        .thenBy { it.title }

data class DayPlan(
    val highlighted: List<Task>,
    /** Wenn noch Luft ist. */
    val rest: List<Task>,
) {
    val size: Int get() = highlighted.size + rest.size
}

/** Offene Aufgaben, die [today] dran und möglich sind. */
fun List<Task>.dayPlan(today: LocalDate): DayPlan {
    val due =
        filter { it.isOpen && it.startDate <= today && it.isPossibleOn(today) }
            .sortedWith(needOrder(today))
    return DayPlan(due.take(HIGHLIGHT_LIMIT), due.drop(HIGHLIGHT_LIMIT))
}
