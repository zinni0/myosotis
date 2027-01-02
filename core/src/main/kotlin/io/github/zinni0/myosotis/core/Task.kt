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

/** Eigener Abstand eines Unterpunkts, gerechnet ab dem letzten Abhaken. */
@Serializable
data class Rhythm(
    val interval: Int,
    val unit: RepeatUnit,
) {
    init {
        require(interval in 1..Repeat.MAX_INTERVAL) { "Ungültiges Intervall: $interval" }
    }
}

@Serializable
data class Subtask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    /** Ohne Angabe gilt die Runde der Aufgabe. */
    val rhythm: Rhythm? = null,
    /** Einmalige verschwinden nach dem Abhaken. */
    val once: Boolean = false,
    /** Ob er sich abhaken lässt, bevor er dran ist. */
    val early: Boolean = true,
    val doneAt: Instant? = null,
    /**
     * Haken davor, damit ein versehentlicher ihn nicht verliert. Beim Zusammenführen auch der,
     * den ein Rundenabschluss bei einem geretteten Unterpunkt geleert hat. Schließt erst
     * das Zusammenführen die Runde ab, gilt das für alle ohne eigenen Rhythmus, siehe [merge].
     */
    val previousDoneAt: Instant? = null,
    /** Offen aus der letzten Runde. */
    val carried: Boolean = false,
    /** Ausgefallene Runden vor der laufenden, siehe [missedRounds]. */
    val missed: Int = 0,
    /** Davor gab es ihn nicht, ohne Angabe schon immer. */
    val addedAt: Instant? = null,
    /** Seit wann er bei eigenem Rhythmus offen ist, ohne je abgehakt zu sein. */
    val dueSince: LocalDate? = null,
)

/** [count] Runden fielen aus, bis am [at] abgehakt wurde, ohne [subtaskId] die der Aufgabe. */
@Serializable
data class MissedRounds(
    val at: Instant,
    val count: Int,
    val subtaskId: String? = null,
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
    val subtasks: List<Subtask> = emptyList(),
    /** Verlauf der ausgefallenen Runden. */
    val missed: List<MissedRounds> = emptyList(),
    val doneAt: Instant? = null,
    val deletedAt: Instant? = null,
    val updatedAt: Instant,
    /** Stand vor der letzten Aktion, für "Rückgängig", siehe [undoLast]. */
    val undo: Task? = null,
) {
    /** Wiederkehrende Aufgaben sind nie erledigt, [doneAt] ist dort die letzte Erledigung. */
    val isDone: Boolean get() = repeat == null && doneAt != null
}
