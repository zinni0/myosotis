package io.github.zinni0.myosotis.app.ui

import io.github.zinni0.myosotis.app.Editor
import io.github.zinni0.myosotis.app.UiState
import io.github.zinni0.myosotis.app.toDraft
import io.github.zinni0.myosotis.core.DueDate
import io.github.zinni0.myosotis.core.PostponedField
import io.github.zinni0.myosotis.core.Postponement
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.Repeat
import io.github.zinni0.myosotis.core.RepeatBasis
import io.github.zinni0.myosotis.core.RepeatUnit
import io.github.zinni0.myosotis.core.Rhythm
import io.github.zinni0.myosotis.core.Subtask
import io.github.zinni0.myosotis.core.Task
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Nur für die Previews. */
internal object SampleData {
    private val day = LocalDate.of(2027, 1, 4)
    private val updatedAt = Instant.parse("2027-01-01T09:00:00Z")

    val tasks =
        listOf(
            Task(
                id = "1",
                title = "Bücher zurückgeben",
                priority = Priority.MUST,
                remindFrom = DueDate(day),
                deadline = DueDate(day.plusWeeks(3), LocalTime.of(18, 0)),
                postponements = listOf(Postponement(updatedAt, PostponedField.DEADLINE, DueDate(day), DueDate(day))),
                updatedAt = updatedAt,
            ),
            Task(
                id = "2",
                title = "Pflanzen gießen",
                notes = "Auch die auf dem Balkon",
                subtasks =
                    listOf(
                        Subtask(id = "s1", title = "Balkon", missed = 1),
                        Subtask(id = "s2", title = "Kakteen", rhythm = Rhythm(3, RepeatUnit.WEEKS), doneAt = updatedAt),
                        Subtask(id = "s3", title = "Dünger kaufen", once = true, carried = true),
                    ),
                remindFrom = DueDate(day.plusDays(1)),
                repeat = Repeat(1, RepeatUnit.WEEKS, RepeatBasis.COMPLETION),
                updatedAt = updatedAt,
            ),
            Task(
                id = "4",
                title = "Geburtstagskarte schreiben",
                priority = Priority.IMPORTANT,
                remindFrom = DueDate(day.minusWeeks(2)),
                deadline = DueDate(day),
                updatedAt = updatedAt,
            ),
            Task(
                id = "3",
                title = "Paket zur Post bringen",
                priority = Priority.LATER,
                remindFrom = DueDate(day.minusDays(3)),
                doneAt = updatedAt,
                updatedAt = updatedAt,
            ),
        )

    private val more =
        listOf(
            "Fahrrad aufpumpen",
            "Fotos sortieren",
            "Lampe reparieren",
            "Brief einwerfen",
            "Stifte spitzen",
        ).mapIndexed {
            index,
            title,
            ->
            Task(id = "more$index", title = title, remindFrom = DueDate(day.plusDays(2)), updatedAt = updatedAt)
        }

    private val later =
        Task(id = "later", title = "Regal aufbauen", remindFrom = DueDate(day.plusWeeks(2)), updatedAt = updatedAt)

    val state = UiState(tasks = tasks + more + later, now = updatedAt.plusSeconds(3600), today = day.plusDays(2))

    val editor = Editor(id = "2", draft = tasks[1].toDraft())
}
