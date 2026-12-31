package io.github.zinni0.myosotis.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

internal fun due(
    date: String,
    time: String? = null,
) = DueDate(LocalDate.parse(date), time?.let(LocalTime::parse))

internal fun task(
    remindFrom: DueDate = due("2026-03-01"),
    deadline: DueDate? = null,
    priority: Priority = Priority.NORMAL,
    repeat: Repeat? = null,
) = Task(
    id = "1",
    title = "Pflanzen gießen",
    priority = priority,
    remindFrom = remindFrom,
    deadline = deadline,
    repeat = repeat,
    updatedAt = Instant.parse("2026-01-01T00:00:00Z"),
)
