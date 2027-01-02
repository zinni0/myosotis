package io.github.zinni0.myosotis.core

import java.io.IOException
import java.time.ZoneId

/** Wie oft bei zwischenzeitlicher Änderung der Datei neu angesetzt wird. */
private const val ATTEMPTS = 5

/** Die Aufgaben auf diesem Gerät. Fehler kommen als [SyncException]. */
interface LocalTasks {
    fun read(): List<Task>

    /** [change] bekommt den aktuellen Stand, dazwischen ändert ihn niemand. */
    fun update(change: (List<Task>) -> List<Task>)
}

/**
 * Gleicht die lokalen Aufgaben mit der verschlüsselten Datei ab. [base] hält den letzten
 * gemeinsamen Stand und darf nur zu diesem entfernten Speicher gehören.
 */
class Sync(
    private val remote: RemoteStore,
    private val local: LocalTasks,
    private val base: TaskStore,
    private val zone: ZoneId,
) {
    /** Wirft [SyncException]. Löschen muss [password] der Aufrufer. */
    fun run(password: CharArray) {
        repeat(ATTEMPTS) { if (attempt(password)) return }
        throw SyncException(SyncFailure.CONFLICT)
    }

    /** `false`, wenn die Datei inzwischen geändert wurde. */
    private fun attempt(password: CharArray): Boolean {
        val ancestor = loadBase()
        val mine = local.read()
        val file = remote.read()
        val theirs = file?.let { open(it.content, password) }
        val merged = combine(ancestor, mine, theirs.orEmpty())
        if (merged != theirs && !remote.write(seal(merged, password), file?.revision)) return false
        // Die Reihenfolge übersteht einen Abbruch nach jedem Schritt.
        saveBase(ancestor + newCommon(ancestor, mine, merged))
        // Was sich seit [mine] lokal geändert hat, bleibt.
        local.update { current -> combine(mine, current, merged) }
        saveBase(merged)
        return true
    }

    /**
     * Neues, das nach dem Übernehmen auf beiden Seiten gleich ist. Fehlte es im Stand, käme
     * nach einem Abbruch ein späteres Löschen nicht durch. Dass es lokal noch fehlt, schadet
     * nicht, eine fehlende Aufgabe ist nicht gelöscht.
     */
    private fun newCommon(
        ancestor: List<Task>,
        mine: List<Task>,
        merged: List<Task>,
    ): List<Task> {
        val known = ancestor.map { it.id }.toSet()
        val own = mine.associateBy { it.id }
        return merged.filter { it.id !in known && (own[it.id] == null || own[it.id] == it) }
    }

    private fun combine(
        ancestor: List<Task>,
        mine: List<Task>,
        theirs: List<Task>,
    ): List<Task> =
        try {
            merge(ancestor, mine, theirs, zone)
        } catch (_: IllegalArgumentException) {
            throw SyncException(SyncFailure.DAMAGED)
        }

    private fun open(
        content: ByteArray,
        password: CharArray,
    ): List<Task> =
        try {
            TaskJson.decode(TaskCipher.decrypt(content, password).decodeToString())
        } catch (_: UnknownFormatException) {
            throw SyncException(SyncFailure.UNKNOWN_FORMAT)
        } catch (_: DecryptionFailedException) {
            throw SyncException(SyncFailure.UNDECRYPTABLE)
        } catch (_: NewerFormatException) {
            throw SyncException(SyncFailure.NEWER_FORMAT)
        } catch (_: IllegalArgumentException) {
            throw SyncException(SyncFailure.DAMAGED)
        }

    /** Der einzige Weg ins Daten-Repo, hochgeladen wird nur Verschlüsseltes. */
    private fun seal(
        tasks: List<Task>,
        password: CharArray,
    ): ByteArray {
        val sealed = TaskCipher.encrypt(TaskJson.encode(tasks).toByteArray(), password)
        // Sonst entstünde eine Datei, die sich nicht wieder holen ließe.
        if (sealed.size > MAX_FILE_BYTES) throw SyncException(SyncFailure.TOO_LARGE)
        return sealed
    }

    private fun loadBase(): List<Task> =
        try {
            base.load()
        } catch (_: IOException) {
            throw SyncException(SyncFailure.LOCAL_UNREADABLE)
        } catch (_: IllegalArgumentException) {
            throw SyncException(SyncFailure.LOCAL_UNREADABLE)
        }

    private fun saveBase(tasks: List<Task>) {
        try {
            base.save(tasks)
        } catch (_: IOException) {
            throw SyncException(SyncFailure.LOCAL_SAVE_FAILED)
        }
    }
}
