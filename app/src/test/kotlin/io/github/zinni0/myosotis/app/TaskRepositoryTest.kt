package io.github.zinni0.myosotis.app

import io.github.zinni0.myosotis.core.TaskStore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createDirectory
import kotlin.io.path.readText
import kotlin.io.path.writeText

class TaskRepositoryTest {
    @TempDir
    lateinit var directory: Path

    private val file get() = directory.resolve("tasks.json")
    private val repository get() = TaskRepository(TaskStore(file))

    @Test
    fun `changes are saved`() {
        repository.update { it + task() }

        assertEquals(StoreResult.Success(listOf(task())), repository.read())
    }

    @Test
    fun `an unreadable file is never overwritten`() {
        file.writeText("kaputt")

        assertEquals(StoreResult.Unreadable, repository.read())
        assertEquals(StoreResult.Unreadable, repository.update { it + task() })
        assertEquals("kaputt", file.readText())
    }

    @Test
    fun `a value out of range is not saved`() {
        repository.update { it + task() }

        val result = repository.update { it + task(id = "2", remindFrom = due("+10000-01-01")) }

        assertEquals(StoreResult.SaveFailed, result)
        assertEquals(StoreResult.Success(listOf(task())), repository.read())
    }

    @Test
    fun `a failed save is reported`() {
        val readOnly = directory.resolve("readonly").createDirectory()
        val repository = TaskRepository(TaskStore(readOnly.resolve("tasks.json")))
        readOnly.toFile().setWritable(false)
        try {
            assertEquals(StoreResult.SaveFailed, repository.update { it + task() })
        } finally {
            readOnly.toFile().setWritable(true)
        }
    }
}
