package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SHAPES = Shapes(medium = RoundedCornerShape(18.dp))

/** Folgt der Einstellung des Systems. */
@Composable
fun MyosotisTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme = if (dark) darkColorScheme().with(DARK_PALETTE) else lightColorScheme().with(LIGHT_PALETTE)
    MaterialTheme(colorScheme = scheme, shapes = SHAPES, typography = TYPOGRAPHY, content = content)
}

private fun ColorScheme.with(palette: Palette): ColorScheme {
    val card = Color(palette.card)
    val line = Color(palette.line)
    val text = Color(palette.text)
    val accent = Color(palette.accent)
    val onAccent = Color(palette.onAccent)
    return copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = line,
        onPrimaryContainer = text,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = line,
        onSecondaryContainer = text,
        tertiary = Color(palette.overdue),
        background = Color(palette.background),
        onBackground = text,
        surface = Color(palette.background),
        onSurface = text,
        surfaceVariant = line,
        onSurfaceVariant = Color(palette.secondaryText),
        surfaceContainerLowest = card,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = card,
        surfaceContainerHighest = card,
        outline = Color(palette.secondaryText),
        outlineVariant = line,
        error = Color(palette.error),
    )
}
