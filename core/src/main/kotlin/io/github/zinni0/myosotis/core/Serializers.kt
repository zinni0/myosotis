package io.github.zinni0.myosotis.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

/** Schreibt einen java.time-Wert als ISO-8601-Text. */
internal open class IsoSerializer<T : Any>(
    name: String,
    private val parse: (String) -> T,
) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor("myosotis.$name", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: T,
    ) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): T {
        val text = decoder.decodeString()
        return try {
            parse(text)
        } catch (e: DateTimeParseException) {
            throw SerializationException("Ungültiger Wert: $text", e)
        }
    }
}

internal object InstantSerializer : IsoSerializer<Instant>("Instant", Instant::parse)

internal object LocalDateSerializer : IsoSerializer<LocalDate>("LocalDate", LocalDate::parse)

internal object LocalTimeSerializer : IsoSerializer<LocalTime>("LocalTime", LocalTime::parse)
