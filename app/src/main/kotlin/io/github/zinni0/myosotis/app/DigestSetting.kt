package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.DigestTimes
import java.time.DateTimeException
import java.time.LocalTime

/** Die gewählten Uhrzeiten des Tagesplans. */
interface DigestSetting {
    var times: DigestTimes
}

/** Fehlendes oder Unbrauchbares ergibt den Standard. */
fun digestTimesOf(
    morning: String?,
    evening: String?,
): DigestTimes {
    val standard = DigestTimes()
    val times = DigestTimes(timeOf(morning) ?: standard.morning, timeOf(evening) ?: standard.evening)
    return if (times.isValid) times else standard
}

private fun timeOf(text: String?): LocalTime? =
    try {
        text?.let(LocalTime::parse)
    } catch (_: DateTimeException) {
        null
    }
