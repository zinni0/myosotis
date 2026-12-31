package io.github.zinni0.myosotis.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Frühere Dateien kennen nur drei Stufen als Text. */
private val FORMER_NAMES = mapOf("high" to Priority.MUST, "medium" to Priority.NORMAL, "low" to Priority.LATER)

/** Schreibt die Stufe als Zahl. */
internal object PrioritySerializer : KSerializer<Priority> {
    override val descriptor = PrimitiveSerialDescriptor("myosotis.Priority", PrimitiveKind.INT)

    override fun serialize(
        encoder: Encoder,
        value: Priority,
    ) = encoder.encodeInt(value.level)

    override fun deserialize(decoder: Decoder): Priority {
        val value = (decoder as JsonDecoder).decodeJsonElement().jsonPrimitive
        val priority =
            if (value.isString) {
                FORMER_NAMES[value.content]
            } else {
                Priority.entries.find { it.level == value.intOrNull }
            }
        return priority ?: throw SerializationException("Unbekannte Priorität: ${value.content}")
    }
}
