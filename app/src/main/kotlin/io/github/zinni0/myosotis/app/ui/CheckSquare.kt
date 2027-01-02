package io.github.zinni0.myosotis.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val DISABLED_ALPHA = 0.38f

/** Eckiger Haken mit 48 dp Fläche zum Antippen. [outline] ist die Farbe des leeren Kästchens. */
@Composable
fun CheckSquare(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    size: Dp = 24.dp,
    corner: Dp = 8.dp,
    outline: Color = MaterialTheme.colorScheme.primary,
) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(corner)
    Box(
        Modifier
            .size(48.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox) { onToggle() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .background(if (checked) accent else Color.Transparent, shape)
                .border(2.dp, if (checked) accent else outline, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Text("✓", color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}
