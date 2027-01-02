package io.github.zinni0.myosotis.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FoldMotionTest {
    @Test
    fun `the chevron points right when closed and down when open`() {
        assertEquals(0f, chevronDegrees(open = false))
        assertEquals(90f, chevronDegrees(open = true))
    }
}
