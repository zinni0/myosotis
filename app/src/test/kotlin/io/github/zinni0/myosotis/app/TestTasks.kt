package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.DueDate
import io.github.zinni0.myosotis.core.Priority
import io.github.zinni0.myosotis.core.Repeat
import io.github.zinni0.myosotis.core.Task
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

internal val NOW: Instant = Instant.parse("2026-03-02T12:00:00Z")
internal val ZONE = ZoneOffset.UTC

internal fun due(
    date: String,
    time: String? = null,
) = DueDate(LocalDate.parse(date), time?.let(LocalTime::parse))

internal fun task(
    id: String = "1",
    remindFrom: DueDate = due("2026-03-01"),
    deadline: DueDate? = null,
    repeat: Repeat? = null,
    priority: Priority = Priority.NORMAL,
) = Task(
    id = id,
    title = "Pflanzen gießen",
    priority = priority,
    remindFrom = remindFrom,
    deadline = deadline,
    repeat = repeat,
    updatedAt = Instant.parse("2026-01-01T00:00:00Z"),
)
