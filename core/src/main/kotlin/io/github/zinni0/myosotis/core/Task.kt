@file:UseSerializers(
    InstantSerializer::class,
    LocalDateSerializer::class,
    LocalTimeSerializer::class,
    DayOfWeekSerializer::class,
)

package io.github.zinni0.myosotis.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/** Wie hartnäckig erinnert werden soll, [level] 5 ist die höchste Stufe. */
@Serializable(with = PrioritySerializer::class)
enum class Priority(
    val level: Int,
) {
    MUST(5),
    IMPORTANT(4),
    NORMAL(3),
    LATER(2),
    SOMEDAY(1),
}

/** Datum in Ortszeit, die Uhrzeit ist freiwillig. */
@Serializable
data class DueDate(
    val date: LocalDate,
    val time: LocalTime? = null,
)

@Serializable
enum class RepeatUnit {
    @SerialName("days")
    DAYS,

    @SerialName("weeks")
    WEEKS,

    @SerialName("months")
    MONTHS,

    @SerialName("years")
    YEARS,
}

/** Wovon aus das nächste Intervall gerechnet wird. */
@Serializable
enum class RepeatBasis {
    @SerialName("scheduled")
    SCHEDULED,

    @SerialName("completion")
    COMPLETION,
}

@Serializable
data class Repeat(
    val interval: Int,
    val unit: RepeatUnit,
    val basis: RepeatBasis,
    /** Gewünschter Tag im Monat, falls ein kürzerer Monat ihn gekürzt hat. */
    val monthDay: Int? = null,
) {
    init {
        require(interval in 1..MAX_INTERVAL) { "Intervall muss zwischen 1 und $MAX_INTERVAL liegen: $interval" }
    }

    companion object {
        const val MAX_INTERVAL = 1000
    }
}

@Serializable
enum class PostponedField {
    @SerialName("remindFrom")
    REMIND_FROM,

    @SerialName("deadline")
    DEADLINE,
}

@Serializable
data class Postponement(
    val at: Instant,
    val field: PostponedField,
    val from: DueDate,
    val to: DueDate,
)

@Serializable
data class Task(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val notes: String = "",
    val priority: Priority = Priority.NORMAL,
    /** Wochentage, an denen die Aufgabe möglich ist, ohne Angabe alle. */
    val days: Set<DayOfWeek> = emptySet(),
    val remindFrom: DueDate,
    val deadline: DueDate? = null,
    val repeat: Repeat? = null,
    /** "Heute nicht": Die laufende Runde ruht bis zu diesem Tag, die Daten der Serie bleiben. */
    val notBefore: LocalDate? = null,
    val postponements: List<Postponement> = emptyList(),
    val doneAt: Instant? = null,
    val deletedAt: Instant? = null,
    val updatedAt: Instant,
    /** Stand vor der letzten Aktion, für "Rückgängig", siehe [undoLast]. */
    val undo: Task? = null,
) {
    /** Wiederkehrende Aufgaben sind nie erledigt, [doneAt] ist dort die letzte Erledigung. */
    val isDone: Boolean get() = repeat == null && doneAt != null
}
