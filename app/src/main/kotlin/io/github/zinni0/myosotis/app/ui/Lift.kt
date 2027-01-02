package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** Weicher, bläulicher Schatten unter einer Kachel. Dunkel hebt sie schon die hellere Fläche ab. */
@Composable
fun Modifier.lifted(shape: Shape = MaterialTheme.shapes.medium): Modifier {
    if (isSystemInDarkTheme()) return this
    val edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val glow = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    return dropShadow(shape, Shadow(radius = 3.dp, color = edge, offset = DpOffset(0.dp, 1.dp)))
        .dropShadow(shape, Shadow(radius = 22.dp, spread = (-6).dp, color = glow, offset = DpOffset(0.dp, 10.dp)))
}
