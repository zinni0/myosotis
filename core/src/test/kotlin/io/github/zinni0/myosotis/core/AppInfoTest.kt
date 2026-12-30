package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AppInfoTest {
    @Test
    fun `message is prefixed with the app name`() {
        assertEquals("Myosotis: Hallo", AppInfo.message("Hallo"))
    }
}
