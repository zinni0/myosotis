package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class TaskStoreTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `missing file means no tasks`() {
        assertEquals(emptyList<Task>(), TaskStore(directory.resolve("tasks.json")).load())
    }

    @Test
    fun `saved tasks can be loaded again`() {
        val store = TaskStore(directory.resolve("neu/tasks.json"))

        store.save(listOf(task()))

        assertEquals(listOf(task()), store.load())
    }

    @Test
    fun `saving replaces the file and leaves nothing behind`() {
        val file = directory.resolve("tasks.json")
        val store = TaskStore(file)
        store.save(listOf(task()))

        store.save(emptyList())

        assertEquals(emptyList<Task>(), store.load())
        assertEquals(listOf(file), Files.list(directory).use { it.toList() })
    }
}
