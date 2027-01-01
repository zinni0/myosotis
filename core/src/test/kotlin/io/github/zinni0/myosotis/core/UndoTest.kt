package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class UndoTest {
    private val now = Instant.parse("2027-01-04T10:00:00Z")
    private val later = now.plusSeconds(60)
    private val friday = LocalDate.parse("2027-01-01")
    private val monthly =
        task(due("2027-01-01"), due("2027-01-31"), repeat = Repeat(1, RepeatUnit.MONTHS, RepeatBasis.SCHEDULED))

    private fun Task.done(at: Instant = now) = complete(at, ZoneOffset.UTC)

    /** Alles wie vorher, nur `updatedAt` ist neu. */
    private fun assertRestored(
        before: Task,
        after: Task,
    ) = assertEquals(before.copy(updatedAt = later), after)

    @Test
    fun `completing can be undone, also after reading the file again`() {
        val before = monthly.skipToday(now, friday)

        val stored = TaskJson.decode(TaskJson.encode(listOf(before.done()))).single()

        assertRestored(before, stored.undoLast(later))
        assertRestored(before, stored.reopen(later))
    }

    @Test
    fun `not today can be undone`() {
        val skipped = monthly.skipToday(now, friday)

        assertEquals(true, skipped.canUndoSkip)
        assertRestored(monthly, skipped.undoLast(later))
        assertEquals(false, monthly.canUndoSkip)
        assertEquals(false, skipped.done().canUndoSkip)
    }

    @Test
    fun `reopening takes back the last completion only`() {
        val once = monthly.done()

        val reopened = once.done(later).reopen(later)

        assertEquals(once.remindFrom, reopened.remindFrom)
        assertEquals(once.doneAt, reopened.doneAt)
    }

    @Test
    fun `a done task without a remembered state is simply opened`() {
        val done = task().copy(doneAt = now)

        assertEquals(null, done.reopen(later).doneAt)
        assertEquals(false, monthly.copy(doneAt = now).canReopen)
    }

    @Test
    fun `only a limited number of states is kept`() {
        val often = (1..30L).fold(monthly) { task, day -> task.done(now.plusSeconds(day * 86_400)) }

        assertEquals(10, generateSequence(often.undo) { it.undo }.count())
    }
}
