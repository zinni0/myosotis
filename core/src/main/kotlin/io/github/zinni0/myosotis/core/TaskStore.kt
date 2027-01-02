package io.github.zinni0.myosotis.core

import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/** Lädt und speichert die Aufgaben in einer JSON-Datei. */
class TaskStore(
    private val file: Path,
) {
    /** Eine fehlende Datei bedeutet: noch keine Aufgaben. */
    fun load(): List<Task> = loadFile().tasks

    /** Wie [load], samt der Kennung. */
    fun loadFile(): TaskFile {
        val text =
            try {
                String(Files.readAllBytes(file), Charsets.UTF_8)
            } catch (_: NoSuchFileException) {
                return TaskFile(emptyList())
            }
        return TaskJson.decodeFile(text)
    }

    /** Ersetzt die Datei in einem Schritt, ein Abbruch hinterlässt keinen halben Stand. */
    fun save(
        tasks: List<Task>,
        fileId: String? = null,
    ) {
        val directory = file.toAbsolutePath().parent
        Files.createDirectories(directory)
        val temporary = Files.createTempFile(directory, "tasks", ".tmp")
        try {
            Files.write(temporary, TaskJson.encode(tasks, fileId).toByteArray(Charsets.UTF_8))
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }
}
