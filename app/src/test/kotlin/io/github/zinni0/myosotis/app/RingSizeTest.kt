package io.github.zinni0.myosotis.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RingSizeTest {
    @Test
    fun `a short number fits the usual ring`() {
        assertEquals(68f, ringSize(26f))
    }

    @Test
    fun `the ring grows around a wide number`() {
        assertEquals(118f, ringSize(90f))
    }
}
