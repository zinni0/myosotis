package io.github.zinni0.myosotis.core

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Format der `tasks.json`. */
object TaskJson {
    private const val VERSION = 1

    @Serializable
    private data class Document(
        val version: Int,
        val tasks: List<Task>,
    )

    // Unbekannte Felder sind ein Fehler, sonst gingen sie beim Speichern verloren.
    @OptIn(ExperimentalSerializationApi::class)
    private val json =
        Json {
            prettyPrint = true
            prettyPrintIndent = "  "
            encodeDefaults = true
            explicitNulls = false
        }

    /** Wirft [SerializationException] bei Werten, die sich nicht wieder lesen ließen. */
    fun encode(tasks: List<Task>): String = json.encodeToString(Document(VERSION, tasks)) + "\n"

    /**
     * Wirft [SerializationException] bei ungültigem Inhalt, bei fremder Version
     * eine andere [IllegalArgumentException].
     */
    fun decode(text: String): List<Task> {
        val document = parse(text)
        require(document.version == VERSION) { "Unbekannte Version: ${document.version}" }
        return document.tasks
    }

    /** Auch die Prüfungen des Modells melden sich als [SerializationException]. */
    private fun parse(text: String): Document =
        try {
            json.decodeFromString<Document>(text)
        } catch (e: SerializationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            throw SerializationException(e.message, e)
        }
}
