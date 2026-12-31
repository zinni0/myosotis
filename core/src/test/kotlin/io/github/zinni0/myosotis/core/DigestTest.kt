package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class DigestTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val times = DigestTimes()

    private fun next(
        after: String,
        of: DigestTimes = times,
    ) = of.nextAfter(LocalDateTime.parse(after).atZone(berlin).toInstant(), berlin)

    private fun local(instant: Instant) = LocalDateTime.ofInstant(instant, berlin).toString()

    @Test
    fun `morning and evening alternate, also across the year`() {
        assertEquals("2026-12-31T18:00", local(next("2026-12-31T07:00")))
        assertEquals("2027-01-01T07:00", local(next("2026-12-31T18:00")))
    }

    @Test
    fun `the local time stays the same across clock changes`() {
        assertEquals(Instant.parse("2026-03-29T05:00:00Z"), next("2026-03-28T19:00"))
        assertEquals(Instant.parse("2026-10-25T06:00:00Z"), next("2026-10-24T19:00"))
    }

    @Test
    fun `a time that is skipped by the clock change still happens`() {
        val early = DigestTimes(morning = LocalTime.of(2, 30))

        assertEquals("2026-03-29T03:30", local(next("2026-03-29T00:00", early)))
    }

    @Test
    fun `the last due digest depends on the time of day`() {
        assertEquals(null, times.digestAt(LocalTime.of(6, 59)))
        assertEquals(Digest.MORNING, times.digestAt(LocalTime.of(7, 0)))
        assertEquals(Digest.EVENING, times.digestAt(LocalTime.of(23, 0)))
    }

    @Test
    fun `morning must be before evening`() {
        assertEquals(false, DigestTimes(LocalTime.of(18, 0), LocalTime.of(7, 0)).isValid)
    }
}
