package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.nio.ByteBuffer

class TaskCipherTest {
    private val password = "Prüf-Passwort".toCharArray()
    private val plaintext = "{\"version\": 1, \"tasks\": []}\n".toByteArray()

    // Unabhängig mit node:crypto erzeugt: Salt 00..0f, Nonce a0..ab, 600000 Iterationen.
    private val vector =
        bytes(
            "4d594f5301000927c0000102030405060708090a0b0c0d0e0fa0a1a2a3a4a5a6a7a8a9aaab" +
                "f6f96b5aeb932766cef2eb2da7ecd8d27965bec8507b6793f70c6e125f8acf1a474aba8bce2166e8592703f7",
        )

    private fun bytes(hex: String) = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun changed(index: Int) = vector.copyOf().also { it[index] = (it[index].toInt() xor 1).toByte() }

    private fun assertUndecryptable(data: ByteArray) {
        assertThrows(DecryptionFailedException::class.java) { TaskCipher.decrypt(data, password) }
    }

    private fun assertUnknownFormat(data: ByteArray) {
        assertThrows(UnknownFormatException::class.java) { TaskCipher.decrypt(data, password) }
    }

    @Test
    fun `the fixed vector stays readable`() {
        assertArrayEquals(plaintext, TaskCipher.decrypt(vector, password))
    }

    @Test
    fun `encrypted data can be decrypted again`() {
        listOf(plaintext, ByteArray(0)).forEach {
            assertArrayEquals(it, TaskCipher.decrypt(TaskCipher.encrypt(it, password), password))
        }
    }

    @Test
    fun `the same input gives different bytes each time`() {
        val first = TaskCipher.encrypt(plaintext, password)
        val second = TaskCipher.encrypt(plaintext, password)

        // Salt ab Byte 9, Nonce ab Byte 25, Chiffrat ab Byte 37.
        listOf(9 to 25, 25 to 37, 37 to first.size).forEach { (from, to) ->
            assertFalse(first.copyOfRange(from, to).contentEquals(second.copyOfRange(from, to)))
        }
    }

    @Test
    fun `a wrong password is rejected`() {
        assertThrows(DecryptionFailedException::class.java) {
            TaskCipher.decrypt(vector, "Pruf-Passwort".toCharArray())
        }
    }

    @Test
    fun `changed identifier or version means unknown format`() {
        listOf(0, 3, 4).forEach { assertUnknownFormat(changed(it)) }
    }

    @Test
    fun `changed header or content is rejected`() {
        // Iterationen (oberstes und unterstes Byte), Salt, Nonce, Chiffrat, Prüfwert.
        listOf(5, 8, 9, 25, 37, vector.lastIndex).forEach { assertUndecryptable(changed(it)) }
    }

    @Test
    fun `iterations out of range are rejected`() {
        listOf(-1, 0, 599_999, 10_000_001, Int.MAX_VALUE).forEach {
            val data = vector.copyOf()
            ByteBuffer.wrap(data).putInt(5, it)

            assertUndecryptable(data)
        }
    }

    @Test
    fun `truncated data is rejected`() {
        listOf(0, 4).forEach { assertUnknownFormat(vector.copyOf(it)) }
        listOf(5, 36, 37, 52, vector.size - 1).forEach { assertUndecryptable(vector.copyOf(it)) }
    }

    @Test
    fun `plain json is not taken for encrypted data`() {
        assertUnknownFormat(plaintext)
    }

    @Test
    fun `composed and decomposed umlauts are the same password`() {
        val composed = "Pr\u00fcf-Passwort".toCharArray()
        val decomposed = "Pru\u0308f-Passwort".toCharArray()

        assertArrayEquals(plaintext, TaskCipher.decrypt(vector, decomposed))
        assertArrayEquals(plaintext, TaskCipher.decrypt(TaskCipher.encrypt(plaintext, decomposed), composed))
        assertArrayEquals("Pru\u0308f-Passwort".toCharArray(), decomposed)
    }

    @Test
    fun `an empty password is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { TaskCipher.encrypt(plaintext, CharArray(0)) }
        assertThrows(IllegalArgumentException::class.java) { TaskCipher.decrypt(vector, CharArray(0)) }
    }

    @Test
    fun `the password of the caller is left as it is`() {
        TaskCipher.decrypt(vector, password)

        assertArrayEquals("Prüf-Passwort".toCharArray(), password)
    }
}
