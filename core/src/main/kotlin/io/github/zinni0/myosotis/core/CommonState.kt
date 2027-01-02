package io.github.zinni0.myosotis.core

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries

/** So beginnen die Dateien mit dem gemeinsamen Stand. */
private const val PREFIX = "sync-base-"

/**
 * Der letzte gemeinsame Stand mit dem Repo [repository], unabhängig vom Token. Er gehört zu der
 * Datei, deren Kennung er trägt. Wurde sie neu angelegt, etwa für ein neues Passwort, gilt er nicht.
 */
internal class CommonState(
    private val directory: Path,
    repository: String,
) {
    private val file = directory.resolve("$PREFIX$repository.json")
    private val store = TaskStore(file)

    /** Leer ohne passenden Stand, [fileId] ist die Kennung der Datei im Repo. */
    fun load(fileId: String?): List<Task> {
        val state =
            try {
                store.loadFile()
            } catch (_: IOException) {
                throw SyncException(SyncFailure.BASE_DAMAGED)
            } catch (_: IllegalArgumentException) {
                throw SyncException(SyncFailure.BASE_DAMAGED)
            }
        return if (fileId != null && state.fileId == fileId) state.tasks else emptyList()
    }

    /** Stand und Kennung in einem Schritt. */
    fun save(
        tasks: List<Task>,
        fileId: String,
    ) {
        try {
            store.save(tasks, fileId)
        } catch (_: IOException) {
            throw SyncException(SyncFailure.LOCAL_SAVE_FAILED)
        }
    }

    /** Stände anderer Repos. Ein Rest, der sich nicht löschen lässt, fällt beim nächsten Mal an. */
    fun removeOthers() = remove(directory) { it != file.fileName }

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
