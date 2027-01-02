package io.github.zinni0.myosotis.core

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** Die Datei stammt von einer neueren Version der App oder des Werkzeugs am PC. */
class NewerFormatException : IllegalArgumentException("Neueres Format der tasks.json")

/** [fileId] unterscheidet eine neu angelegte Datei im Daten-Repo von der bisherigen. */
class TaskFile(
    val tasks: List<Task>,
    val fileId: String? = null,
)

/** Format der `tasks.json`. */
object TaskJson {
    private const val VERSION = 1

    @Serializable
    private data class Document(
        val version: Int,
        val tasks: List<Task>,
        val fileId: String? = null,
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
    fun encode(
        tasks: List<Task>,
        fileId: String? = null,
    ): String = json.encodeToString(Document(VERSION, tasks, fileId)) + "\n"

    /**
     * Wirft [SerializationException] bei ungültigem Inhalt, bei fremder Version
     * eine andere [IllegalArgumentException], bei neuerer [NewerFormatException].
     */
    fun decode(text: String): List<Task> = decodeFile(text).tasks

    /** Wie [decode], samt der Kennung. */
    fun decodeFile(text: String): TaskFile {
        val document =
            try {
                parse(text)
            } catch (e: SerializationException) {
                // Neue Felder sollen nicht als Beschädigung erscheinen.
                if (isNewer(text)) throw NewerFormatException()
                throw e
            }
        if (document.version > VERSION) throw NewerFormatException()
        require(document.version == VERSION) { "Unbekannte Version: ${document.version}" }
        return TaskFile(document.tasks, document.fileId)
    }

    private fun isNewer(text: String): Boolean =
        try {
            val version = (json.parseToJsonElement(text) as? JsonObject)?.get("version") as? JsonPrimitive
            (version?.intOrNull ?: VERSION) > VERSION
        } catch (_: SerializationException) {
            false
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
