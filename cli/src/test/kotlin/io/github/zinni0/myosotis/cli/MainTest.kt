package io.github.zinni0.myosotis.cli

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MainTest {
    @Test
    fun `usage names the app`() {
        assertEquals("Myosotis: noch keine Befehle.", usage())
    }
}
