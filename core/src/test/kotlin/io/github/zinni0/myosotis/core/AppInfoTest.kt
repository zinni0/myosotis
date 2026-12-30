package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AppInfoTest {
    @Test
    fun `title joins name and version`() {
        assertEquals("Myosotis 1.2.3", AppInfo.title("1.2.3"))
    }
}
