package io.github.zinni0.myosotis.core

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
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

    fun encode(tasks: List<Task>): String = json.encodeToString(Document(VERSION, tasks)) + "\n"

    /** Wirft [IllegalArgumentException] bei ungültigem Inhalt oder fremder Version. */
    fun decode(text: String): List<Task> {
        val document = json.decodeFromString<Document>(text)
        require(document.version == VERSION) { "Unbekannte Version: ${document.version}" }
        return document.tasks
    }
}
