package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.Priority

private const val FIRST_BAR = 6f
private const val BAR_STEP = 2.5f

/** Ein Balken der Priorität, [height] in dp. */
data class PriorityBar(
    val height: Float,
    val filled: Boolean,
)

/** Fünf aufsteigende Balken, so viele gefüllt wie die Stufe. */
fun priorityBars(priority: Priority): List<PriorityBar> =
    Priority.entries.indices.map { PriorityBar(FIRST_BAR + it * BAR_STEP, filled = it < priority.level) }
