package io.github.zinni0.myosotis.core

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

enum class Digest { MORNING, EVENING }

/** Uhrzeiten des Tagesplans. Sie sind ausdrücklich gewählt, die Ruhezeit verschiebt sie nicht. */
data class DigestTimes(
    val morning: LocalTime = LocalTime.of(7, 0),
    val evening: LocalTime = LocalTime.of(18, 0),
) {
    val isValid: Boolean get() = morning < evening

    fun nextAfter(
        after: Instant,
        zone: ZoneId,
    ): Instant =
        generateSequence(after.atZone(zone).toLocalDate()) { it.plusDays(1) }
            .flatMap { sequenceOf(it.atTime(morning), it.atTime(evening)) }
            .map { it.atZone(zone).toInstant() }
            .first { it > after }

    /** Welcher Plan um [time] zuletzt fällig war, vor dem ersten keiner. */
    fun digestAt(time: LocalTime): Digest? =
        when {
            time >= evening -> Digest.EVENING
            time >= morning -> Digest.MORNING
            else -> null
        }
}
