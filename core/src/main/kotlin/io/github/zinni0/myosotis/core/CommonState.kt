package io.github.zinni0.myosotis.core

import java.io.IOException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries

/** So beginnen die Dateien mit dem gemeinsamen Stand. */
private const val PREFIX = "sync-base-"

/**
 * Der letzte gemeinsame Stand mit dem Repo [repository], unabhängig vom Token. Daneben liegt die
 * zuletzt gesehene verschlüsselte Datei: Lässt sie sich nicht mit dem heutigen Passwort öffnen,
 * wurde die Datei mit einem neuen neu angelegt, und der Stand gehört nicht mehr dazu.
 */
internal class CommonState(
    private val directory: Path,
    repository: String,
) {
    private val tasksFile = directory.resolve("$PREFIX$repository.json")
    private val seenFile = directory.resolve("$PREFIX$repository.seen")

    /** Leer ohne passenden Stand, [content] ist die Datei im Repo. */
    fun load(
        content: ByteArray?,
        password: CharArray,
    ): List<Task> {
        val tasks = loadTasks()
        return if (content != null && matches(content, password)) tasks else emptyList()
    }

    fun save(
        tasks: List<Task>,
        content: ByteArray,
    ) {
        try {
            // Erst der Stand: Bricht es dazwischen ab, gilt höchstens zu wenig als gemeinsam.
            TaskStore(tasksFile).save(tasks)
            Files.write(seenFile, content)
        } catch (_: IOException) {
            throw SyncException(SyncFailure.LOCAL_SAVE_FAILED)
        }
    }

    /** Stände anderer Repos. Ein Rest, der sich nicht löschen lässt, fällt beim nächsten Mal an. */
    fun removeOthers() = remove(directory) { it != tasksFile.fileName && it != seenFile.fileName }

    private fun loadTasks(): List<Task> =
        try {
            TaskStore(tasksFile).load()
        } catch (_: IOException) {
            throw SyncException(SyncFailure.LOCAL_UNREADABLE)
        } catch (_: IllegalArgumentException) {
            throw SyncException(SyncFailure.LOCAL_UNREADABLE)
        }

    private fun matches(
        content: ByteArray,
        password: CharArray,
    ): Boolean {
        val seen =
            try {
                Files.readAllBytes(seenFile)
            } catch (_: NoSuchFileException) {
                return false
            } catch (_: IOException) {
                throw SyncException(SyncFailure.LOCAL_UNREADABLE)
            }
        // Meist unverändert, dann muss nicht entschlüsselt werden.
        if (seen.contentEquals(content)) return true
        return try {
            TaskCipher.decrypt(seen, password).fill(0)
            true
        } catch (_: TaskCipherException) {
            false
        }
    }

    companion object {
        fun remove(
            directory: Path,
            which: (Path) -> Boolean = { true },
        ) {
            try {
                if (!Files.isDirectory(directory)) return
                directory.listDirectoryEntries("$PREFIX*").filter { which(it.fileName) }.forEach(Files::deleteIfExists)
            } catch (_: IOException) {
                // Siehe removeOthers.
            }
        }
    }
}
