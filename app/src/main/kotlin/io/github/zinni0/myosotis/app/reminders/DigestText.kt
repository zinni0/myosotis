package io.github.zinni0.myosotis.app.reminders

import io.github.zinni0.myosotis.core.DayPlan
import io.github.zinni0.myosotis.core.Task

/** Zeilen der Sammelmeldung: erst die hervorgehobenen Aufgaben, dann unter [restHeading] der Rest. */
fun digestLines(
    plan: DayPlan,
    restHeading: String,
    line: (Task) -> String,
): List<String> {
    val rest = if (plan.rest.isEmpty()) emptyList() else listOf(restHeading) + plan.rest.map(line)
    return plan.highlighted.map(line) + rest
}
