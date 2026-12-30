package io.github.zinni0.myosotis.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class StartTextTest {
    @Test
    fun `start text names the app`() {
        assertEquals("Myosotis ist bereit.", startText())
    }
}
