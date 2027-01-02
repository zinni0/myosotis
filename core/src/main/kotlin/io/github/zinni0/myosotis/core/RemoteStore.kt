package io.github.zinni0.myosotis.core

/** Größer darf die verschlüsselte Datei nicht sein. */
const val MAX_FILE_BYTES = 10 * 1024 * 1024

/** Warum ein Abgleich nicht gelungen ist. */
enum class SyncFailure {
    OFFLINE,
    TOKEN_REJECTED,
    ACCESS_DENIED,
    REPOSITORY_MISSING,
    REPOSITORY_PUBLIC,
    SERVER,
    TOO_LARGE,
    CONFLICT,

    /** Falsches Passwort oder beschädigt, beides lässt sich nicht unterscheiden. */
    UNDECRYPTABLE,
    UNKNOWN_FORMAT,
    NEWER_FORMAT,

    /** Entschlüsselt, aber der Inhalt ergibt keine Aufgaben. */
    DAMAGED,
    LOCAL_UNREADABLE,

    /** Der gemeinsame Stand lässt sich nicht lesen, er lässt sich ohne Datenverlust verwerfen. */
    BASE_DAMAGED,
    LOCAL_SAVE_FAILED,
    UNEXPECTED,
}

/** Die Meldung nennt nur die Art, nie Inhalte, Token oder Passwort. */
class SyncException(
    val failure: SyncFailure,
) : Exception(failure.name)

/** [revision] ändert sich mit jedem Schreiben. */
class RemoteFile(
    val content: ByteArray,
    val revision: String,
)

/** Die verschlüsselte Datei im Daten-Repo. Fehler kommen als [SyncException]. */
interface RemoteStore {
    /** Unveränderliche Kennung des Repos, nur Ziffern und Buchstaben. Gilt nach [read]. */
    fun id(): String

    /** `null`, wenn es die Datei noch nicht gibt. */
    fun read(): RemoteFile?

    /**
     * Ersetzt den Stand [previous], `null` legt die Datei an. `false` heißt, sie wurde
     * inzwischen geändert und nicht überschrieben.
     */
    fun write(
        content: ByteArray,
        previous: String?,
    ): Boolean
}
