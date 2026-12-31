package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.app.ui.DARK_PALETTE
import io.github.zinni0.myosotis.app.ui.LIGHT_PALETTE
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.pow

class PaletteTest {
    /** Kontrast nach WCAG. */
    private fun contrast(
        first: Long,
        second: Long,
    ): Double {
        fun luminance(color: Long): Double {
            fun channel(shift: Int): Double {
                val value = ((color shr shift) and 0xFF) / 255.0
                return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
        }
        val (dark, light) = listOf(luminance(first), luminance(second)).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    @Test
    fun `all text colours are readable in both themes`() {
        listOf(LIGHT_PALETTE, DARK_PALETTE).forEach { palette ->
            val texts = listOf(palette.text, palette.secondaryText, palette.accent, palette.overdue, palette.error)
            val pairs =
                texts.flatMap { listOf(it to palette.background, it to palette.card) } +
                    (palette.onAccent to palette.accent) +
                    (palette.text to palette.line)

            pairs.forEach { (text, back) ->
                assertTrue(contrast(text, back) >= 4.5, "%X auf %X".format(text, back))
            }
        }
    }
}
