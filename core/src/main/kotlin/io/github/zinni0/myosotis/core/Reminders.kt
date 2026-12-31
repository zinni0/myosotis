package io.github.zinni0.myosotis.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

private val QUIET_FROM = LocalTime.of(22, 0)
private val QUIET_UNTIL = LocalTime.of(7, 0)

/** So viele Tage vor der `deadline` wird dichter erinnert, danach ebenso. */
internal const val URGENT_DAYS = 2L

private fun hours(vararg hours: Int) = hours.map { LocalTime.of(it, 0) }

private val REGULAR_TIMES = hours(9, 13, 17, 21)
private val URGENT_TIMES = hours(8, 10, 12, 14, 16, 18, 20)

/** Nur Stufe 5 und Aufgaben mit fester Uhrzeit melden sich einzeln, die anderen über den Tagesplan. */
val Task.remindsIndividually: Boolean get() = priority == Priority.MUST || remindFrom.time != null

/**
 * Nächste einzelne Erinnerung nach [after] an einem möglichen Tag, sonst `null`.
 * Stufe 5 wiederholt sich, eine feste Uhrzeit allein meldet sich einmal. Alle Uhrzeiten gelten in [zone].
 */
fun Task.nextReminder(
    after: Instant,
    zone: ZoneId,
): Instant? {
    if (!isOpen || !remindsIndividually) return null
    val requested = outsideQuietHours(remindFrom.date.atTime(remindFrom.time ?: LocalTime.MIDNIGHT))
    val start = firstPossibleDayFrom(requested.toLocalDate()).atTime(requested.toLocalTime())

    fun LocalDateTime.instant() = atZone(zone).toInstant()

    if (priority != Priority.MUST) return start.instant().takeIf { it > after }
    val firstDay = maxOf(start.toLocalDate(), after.atZone(zone).toLocalDate())
    return generateSequence(firstDay) { it.plusDays(1) }
        .filter(::isPossibleOn)
        .flatMap { day -> remindersOn(day, start) }
        .first { it.instant() > after }
        .instant()
}

/** Aufsteigend. Eine Uhrzeit in `remindFrom` ergibt am ersten Tag eine eigene Erinnerung. */
private fun Task.remindersOn(
    day: LocalDate,
    start: LocalDateTime,
): List<LocalDateTime> {
    val regular = REGULAR_TIMES.map(day::atTime).filterNot { isUrgentAt(it) }
    val urgent = URGENT_TIMES.map(day::atTime).filter { isUrgentAt(it) }
    val first = listOf(start).filter { remindFrom.time != null && it.toLocalDate() == day }
    return (first + regular + urgent).filter { it >= start }.sorted()
}

/** Die letzten [URGENT_DAYS] Tage vor der `deadline`, ohne Uhrzeit zählt ihr Tag ganz. */
private fun Task.isUrgentAt(time: LocalDateTime): Boolean {
    val deadline = deadline ?: return false
    val end = deadline.time?.let(deadline.date::atTime) ?: deadline.date.plusDays(1).atStartOfDay()
    return time >= end.minusDays(URGENT_DAYS)
}

/** [time] selbst oder, in der Ruhezeit, deren Ende. */
fun outsideQuietHours(time: LocalDateTime): LocalDateTime =
    when {
        time.toLocalTime() < QUIET_UNTIL -> time.toLocalDate().atTime(QUIET_UNTIL)
        time.toLocalTime() >= QUIET_FROM -> time.toLocalDate().plusDays(1).atTime(QUIET_UNTIL)
        else -> time
    }
