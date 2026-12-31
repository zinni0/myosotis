package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.DueDate
import io.github.zinni0.myosotis.core.Task
import java.time.LocalDate

/** Ein Teil der zweiten Zeile einer Aufgabe. */
sealed interface MetaPart {
    data object Overdue : MetaPart

    data class StartsOn(
        val date: LocalDate,
    ) : MetaPart

    data class Until(
        val deadline: DueDate,
    ) : MetaPart

    data class Missed(
        val rounds: Int,
    ) : MetaPart

    data class OpenSince(
        val days: Int,
    ) : MetaPart

    data object Repeats : MetaPart

    data class Postponed(
        val count: Int,
    ) : MetaPart
}

/** Was unter einer offenen Aufgabe steht. Überfälliges bleibt kurz, nur mit dem wichtigsten Grund. */
fun UiState.metaParts(task: Task): List<MetaPart> {
    val startsOn = startsOn(task)
    val since = daysOpen(task).takeIf { it > 0 }?.let(MetaPart::OpenSince)
    val until = task.deadline?.let(MetaPart::Until)
    val missed = missedRounds(task).takeIf { it > 0 }?.let(MetaPart::Missed)
    // Steht schon ein Startdatum da, wäre "Überfällig" daneben widersprüchlich.
    if (startsOn == null && isOverdue(task)) return listOfNotNull(MetaPart.Overdue, missed ?: since ?: until)
    return listOfNotNull(
        missed,
        startsOn?.let(MetaPart::StartsOn),
        until,
        since,
        MetaPart.Repeats.takeIf { task.repeat != null },
        postponements(task).takeIf { it > 0 }?.let(MetaPart::Postponed),
    )
}
