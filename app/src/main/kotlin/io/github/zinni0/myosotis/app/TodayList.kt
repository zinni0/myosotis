package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.HIGHLIGHT_LIMIT
import io.github.zinni0.myosotis.core.Task
import io.github.zinni0.myosotis.core.isOverdue
import io.github.zinni0.myosotis.core.isPossibleOn
import io.github.zinni0.myosotis.core.startDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Die Abschnitte der Startseite. */
data class TodayList(
    val overdue: List<Task> = emptyList(),
    val today: List<Task> = emptyList(),
    /** Wenn noch Luft ist. */
    val rest: List<Task> = emptyList(),
    val later: List<Task> = emptyList(),
    val done: List<Task> = emptyList(),
    val doneToday: Int = 0,
) {
    /** Was heute insgesamt dran war oder ist. */
    val total: Int get() = doneToday + overdue.size + today.size + rest.size

    val nothingLeft: Boolean get() = overdue.isEmpty() && today.isEmpty() && rest.isEmpty()

    val progress: Float get() = if (total == 0) 0f else doneToday.toFloat() / total
}

/** [tasks] sind bereits sortiert, siehe [visible]. */
fun todayList(
    tasks: List<Task>,
    now: LocalDateTime,
    zone: ZoneId,
): TodayList {
    val date = now.toLocalDate()

    fun Task.doneNow() = doneAt?.atZone(zone)?.toLocalDate() == date

    val (finished, open) = tasks.partition { it.isDone }
    val (due, later) = open.partition { it.startDate <= date && it.isPossibleOn(date) }
    val (overdue, onTime) = due.partition { it.isOverdue(now) }
    // Wiederkehrendes ist nie erledigt, die heutige Runde zählt trotzdem.
    val done = (finished + open.filter { it.doneNow() }).sortedByDescending { it.doneAt }
    return TodayList(
        overdue = overdue,
        today = onTime.take(HIGHLIGHT_LIMIT),
        rest = onTime.drop(HIGHLIGHT_LIMIT),
        later = later,
        done = done,
        doneToday = done.count { it.doneNow() },
    )
}
