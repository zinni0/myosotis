package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.SyncFailure
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SyncSchedulerTest {
    @Test
    fun `only passing failures are retried`() {
        val retried = SyncFailure.entries.filter { shouldRetry(it, 0) }

        assertEquals(listOf(SyncFailure.OFFLINE, SyncFailure.SERVER, SyncFailure.CONFLICT), retried)
        assertFalse(shouldRetry(null, 0))
    }

    @Test
    fun `it is retried only a few times`() {
        assertTrue(shouldRetry(SyncFailure.OFFLINE, 2))
        assertFalse(shouldRetry(SyncFailure.OFFLINE, 3))
    }
}
