package io.github.zinni0.myosotis.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private val QUIET_FROM = LocalTime.of(22, 0)
private val QUIET_UNTIL = LocalTime.of(8, 0)

/** So viele Tage vor der `deadline` wird dichter erinnert, danach ebenso. */
internal const val URGENT_DAYS = 2L

private data class Rhythm(
    val everyDays: Int,
    val times: List<LocalTime>,
)

private fun rhythm(
    everyDays: Int,
    vararg hours: Int,
) = Rhythm(everyDays, hours.map { LocalTime.of(it, 0) })

private fun Priority.rhythm(urgent: Boolean): Rhythm =
    when (this) {
        Priority.LATER, Priority.SOMEDAY -> if (urgent) rhythm(1, 9) else rhythm(3, 9)
        Priority.IMPORTANT, Priority.NORMAL -> if (urgent) rhythm(1, 9, 17) else rhythm(1, 9)
        Priority.MUST -> if (urgent) rhythm(1, 8, 10, 12, 14, 16, 18, 20) else rhythm(1, 9, 13, 17, 21)
    }

/**
 * Nächste Erinnerung nach [after], oder `null` bei erledigten und gelöschten Aufgaben.
 * Alle Uhrzeiten gelten in [zone].
 */
fun Task.nextReminder(
    after: Instant,
    zone: ZoneId,
): Instant? {
    if (isDone || deletedAt != null) return null
    val start = outsideQuietHours(remindFrom.date.atTime(remindFrom.time ?: LocalTime.MIDNIGHT))
    val firstDay = maxOf(start.toLocalDate(), after.atZone(zone).toLocalDate())

    fun LocalDateTime.instant() = atZone(zone).toInstant()

    return generateSequence(firstDay) { it.plusDays(1) }
        .flatMap { day -> remindersOn(day, start) }
        .first { it.instant() > after }
        .instant()
}

/** Aufsteigend. Eine Uhrzeit in `remindFrom` ergibt am ersten Tag eine eigene Erinnerung. */
private fun Task.remindersOn(
    day: LocalDate,
    start: LocalDateTime,
): List<LocalDateTime> {
    val daysSinceStart = ChronoUnit.DAYS.between(start.toLocalDate(), day)
    val regular = slots(day, daysSinceStart, urgent = false).filterNot { isUrgentAt(it) }
    val urgent = slots(day, daysSinceStart, urgent = true).filter { isUrgentAt(it) }
    val first = listOf(start).filter { remindFrom.time != null && it.toLocalDate() == day }
    return (first + regular + urgent).filter { it >= start }.sorted()
}

private fun Task.slots(
    day: LocalDate,
    daysSinceStart: Long,
    urgent: Boolean,
): List<LocalDateTime> {
    val rhythm = priority.rhythm(urgent)
    return if (daysSinceStart % rhythm.everyDays == 0L) rhythm.times.map(day::atTime) else emptyList()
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
