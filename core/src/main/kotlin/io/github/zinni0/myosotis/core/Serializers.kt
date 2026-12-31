package io.github.zinni0.myosotis.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

/** Jahre, die eine Aufgabe enthalten darf. Weit außerhalb davon hängen oder scheitern die Berechnungen. */
val SUPPORTED_YEARS = 1970..9999

private val SUPPORTED_INSTANTS =
    Instant.parse(
        "${SUPPORTED_YEARS.first}-01-01T00:00:00Z",
    )..Instant.parse("${SUPPORTED_YEARS.last}-12-31T23:59:59.999999999Z")

/** Schreibt einen java.time-Wert als ISO-8601-Text. */
internal open class IsoSerializer<T : Any>(
    name: String,
    private val parse: (String) -> T,
    private val isSupported: (T) -> Boolean = { true },
) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor("myosotis.$name", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: T,
    ) {
        requireSupported(value)
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): T {
        val text = decoder.decodeString()
        val value =
            try {
                parse(text)
            } catch (e: DateTimeParseException) {
                throw SerializationException("Ungültiger Wert: $text", e)
            }
        requireSupported(value)
        return value
    }

    /** Gilt auch beim Schreiben, sonst entstünde eine Datei, die sich nicht mehr lesen lässt. */
    private fun requireSupported(value: T) {
        if (!isSupported(value)) throw SerializationException("Wert außerhalb des Bereichs: $value")
    }
}

internal object InstantSerializer : IsoSerializer<Instant>("Instant", Instant::parse, { it in SUPPORTED_INSTANTS })

internal object LocalDateSerializer :
    IsoSerializer<LocalDate>("LocalDate", LocalDate::parse, { it.year in SUPPORTED_YEARS })

internal object LocalTimeSerializer : IsoSerializer<LocalTime>("LocalTime", LocalTime::parse)

/** Wochentage als englischer Name in Kleinbuchstaben. */
internal object DayOfWeekSerializer : KSerializer<DayOfWeek> {
    override val descriptor = PrimitiveSerialDescriptor("myosotis.DayOfWeek", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: DayOfWeek,
    ) = encoder.encodeString(value.name.lowercase())

    override fun deserialize(decoder: Decoder): DayOfWeek {
        val text = decoder.decodeString()
        return DayOfWeek.entries.find { it.name.lowercase() == text }
            ?: throw SerializationException("Unbekannter Wochentag: $text")
    }
}
