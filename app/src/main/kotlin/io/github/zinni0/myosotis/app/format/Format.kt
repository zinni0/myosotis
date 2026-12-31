package io.github.zinni0.myosotis.app.format

import io.github.zinni0.myosotis.core.DueDate
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE = DateTimeFormatter.ofPattern("d. MMM yyyy", Locale.GERMANY)
private val LONG_DATE = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMANY)
private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMANY)

private const val MILLIS_PER_DAY = 86_400_000L

fun formatDate(date: LocalDate): String = date.format(DATE)

/** Mit Wochentag, ohne Jahr. */
fun formatDayHeading(date: LocalDate): String = date.format(LONG_DATE)

fun formatTime(time: LocalTime): String = time.format(TIME)

fun formatDue(due: DueDate): String =
    listOfNotNull(formatDate(due.date), due.time?.let(::formatTime)).joinToString(", ")

/** Der `DatePicker` rechnet in Millisekunden um Mitternacht UTC. */
fun LocalDate.toPickerMillis(): Long = toEpochDay() * MILLIS_PER_DAY

fun pickerDate(millis: Long): LocalDate = LocalDate.ofEpochDay(Math.floorDiv(millis, MILLIS_PER_DAY))
