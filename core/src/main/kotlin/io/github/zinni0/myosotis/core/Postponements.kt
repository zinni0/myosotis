package io.github.zinni0.myosotis.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Ändert `remindFrom` und `deadline` und protokolliert, was nach hinten verlegt wird.
 * Jede Änderung der Daten durch den Benutzer läuft hierüber, das Schlummern nicht.
 */
fun Task.reschedule(
    at: Instant,
    remindFrom: DueDate = this.remindFrom,
    deadline: DueDate? = this.deadline,
): Task {
    if (remindFrom == this.remindFrom && deadline == this.deadline) return this
    val postponed =
        listOfNotNull(
            postponement(at, PostponedField.REMIND_FROM, this.remindFrom, remindFrom),
            postponement(at, PostponedField.DEADLINE, this.deadline, deadline),
        )
    return copy(
        remindFrom = remindFrom,
        deadline = deadline,
        notBefore = notBefore.takeIf { remindFrom == this.remindFrom },
        postponements = postponements + postponed,
        updatedAt = at,
    )
}

/**
 * "Heute nicht": verschiebt nur die laufende Runde auf den nächsten möglichen Tag und zählt als Aufschub.
 * `remindFrom` und `deadline` bleiben, sonst verschöbe sich die ganze Serie.
 */
fun Task.skipToday(
    at: Instant,
    today: LocalDate,
): Task {
    if (!isOpen || startDate > today || !isPossibleOn(today)) return this
    val next = firstPossibleDayFrom(today.plusDays(1))
    val postponement =
        Postponement(at, PostponedField.REMIND_FROM, DueDate(today, remindFrom.time), DueDate(next, remindFrom.time))
    val skipped = copy(notBefore = next, postponements = postponements + postponement, updatedAt = at)
    return skipped.remembering(this)
}

/** Wie oft in den letzten [weeks] Wochen aufgeschoben wurde. Beide Daten auf einmal zählen einfach. */
fun Task.postponementCount(
    weeks: Int,
    now: Instant,
): Int {
    val since = now - Duration.ofDays(7L * weeks)
    return postponements
        .map { it.at }
        .filter { it > since }
        .distinct()
        .size
}

/** Ein neu gesetztes oder entferntes Datum ist kein Aufschub. */
private fun postponement(
    at: Instant,
    field: PostponedField,
    from: DueDate?,
    to: DueDate?,
): Postponement? {
    if (from == null || to == null || !to.isLaterThan(from, field)) return null
    return Postponement(at, field, from, to)
}

/** Ohne Uhrzeit beginnt `remindFrom` am Anfang des Tages, die `deadline` endet an seinem Ende. */
private fun DueDate.isLaterThan(
    other: DueDate,
    field: PostponedField,
): Boolean {
    val wholeDay = if (field == PostponedField.DEADLINE) LocalTime.MAX else LocalTime.MIN
    return date.atTime(time ?: wholeDay) > other.date.atTime(other.time ?: wholeDay)
}
