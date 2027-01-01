package io.github.zinni0.myosotis.core

import java.time.LocalDate

/** Ab wann die laufende Runde dran ist. */
val Task.startDate: LocalDate get() = maxOf(remindFrom.date, notBefore ?: remindFrom.date)

fun Task.isPossibleOn(date: LocalDate): Boolean = days.isEmpty() || date.dayOfWeek in days

/** [date] selbst oder der nächste mögliche Tag danach. */
fun Task.firstPossibleDayFrom(date: LocalDate): LocalDate =
    generateSequence(date) { it.plusDays(1) }.first(::isPossibleOn)

/** [date] selbst oder der letzte mögliche Tag davor. */
fun Task.lastPossibleDayUntil(date: LocalDate): LocalDate =
    generateSequence(date) { it.minusDays(1) }.first(::isPossibleOn)
