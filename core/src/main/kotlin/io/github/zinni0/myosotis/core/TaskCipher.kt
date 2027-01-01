package io.github.zinni0.myosotis.core

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Fehler beim Entschlüsseln. Die Meldungen enthalten weder Klartext noch Passwort. */
sealed class TaskCipherException(
    message: String,
) : Exception(message)

/** Die Daten sind nicht verschlüsselt oder in einem unbekannten Format. */
class UnknownFormatException : TaskCipherException("Kein bekanntes Verschlüsselungsformat")

/** Das Passwort ist falsch oder die Datei beschädigt, beides lässt sich nicht unterscheiden. */
class DecryptionFailedException : TaskCipherException("Nicht entschlüsselbar: falsches Passwort oder beschädigt")

/**
 * Ende-zu-Ende-Verschlüsselung der `tasks.json` mit AES-256-GCM, der Schlüssel
 * kommt per PBKDF2 aus dem Passwort.
 *
 * Aufbau: Kennung "MYOS" (4 Byte), Formatversion (1), Iterationen (4, big
 * endian), Salt (16), Nonce (12), danach Chiffrat mit Prüfwert. Der Kopf ist
 * als AAD mit authentifiziert.
 *
 * Das Passwort zählt in der Unicode-Form NFC, damit Umlaute von Handy und PC
 * denselben Schlüssel ergeben. Das übergebene Array wird nicht verändert,
 * löschen muss es der Aufrufer.
 */
object TaskCipher {
    private val MAGIC = "MYOS".toByteArray(Charsets.US_ASCII)
    private const val VERSION: Byte = 1
    private const val ITERATIONS = 600_000

    // Die Untergrenze verhindert schwache Schlüssel, die Obergrenze minutenlanges Rechnen.
    private val ACCEPTED_ITERATIONS = ITERATIONS..10_000_000

    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private val PREFIX_BYTES = MAGIC.size + 1
    private val HEADER_BYTES = PREFIX_BYTES + Int.SIZE_BYTES + SALT_BYTES + NONCE_BYTES

    private val random = SecureRandom()

    fun encrypt(
        plaintext: ByteArray,
        password: CharArray,
    ): ByteArray {
        requirePassword(password)
        val salt = randomBytes(SALT_BYTES)
        val nonce = randomBytes(NONCE_BYTES)
        val header =
            ByteBuffer
                .allocate(HEADER_BYTES)
                .put(MAGIC)
                .put(VERSION)
                .putInt(ITERATIONS)
                .put(salt)
                .put(nonce)
                .array()
        val cipher = cipher(Cipher.ENCRYPT_MODE, password, salt, ITERATIONS, nonce)
        cipher.updateAAD(header)
        return header + cipher.doFinal(plaintext)
    }

    /** Wirft [UnknownFormatException] oder [DecryptionFailedException]. */
    fun decrypt(
        data: ByteArray,
        password: CharArray,
    ): ByteArray {
        requirePassword(password)
        if (!hasKnownPrefix(data)) throw UnknownFormatException()
        if (data.size < HEADER_BYTES + TAG_BITS / Byte.SIZE_BITS) throw DecryptionFailedException()

        val fields = ByteBuffer.wrap(data, PREFIX_BYTES, HEADER_BYTES - PREFIX_BYTES)
        val iterations = fields.getInt()
        if (iterations !in ACCEPTED_ITERATIONS) throw DecryptionFailedException()
        val salt = ByteArray(SALT_BYTES).also { fields.get(it) }
        val nonce = ByteArray(NONCE_BYTES).also { fields.get(it) }

        val cipher = cipher(Cipher.DECRYPT_MODE, password, salt, iterations, nonce)
        cipher.updateAAD(data, 0, HEADER_BYTES)
        return try {
            cipher.doFinal(data, HEADER_BYTES, data.size - HEADER_BYTES)
        } catch (_: AEADBadTagException) {
            throw DecryptionFailedException()
        }
    }

    private fun requirePassword(password: CharArray) = require(password.isNotEmpty()) { "Das Passwort ist leer" }

    private fun hasKnownPrefix(data: ByteArray): Boolean =
        data.size >= PREFIX_BYTES &&
            data.copyOf(MAGIC.size).contentEquals(MAGIC) &&
            data[MAGIC.size] == VERSION

    private fun randomBytes(size: Int) = ByteArray(size).also { random.nextBytes(it) }

    private fun cipher(
        mode: Int,
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
        nonce: ByteArray,
    ): Cipher {
        val spec = keySpec(password, salt, iterations)
        var encoded: ByteArray? = null
        try {
            encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            // SecretKeySpec hält eine eigene Kopie, die sich nicht löschen lässt.
            val key = SecretKeySpec(encoded, "AES")
            return Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, key, GCMParameterSpec(TAG_BITS, nonce)) }
        } finally {
            encoded?.fill(0)
            spec.clearPassword()
        }
    }

    private fun keySpec(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
    ): PBEKeySpec {
        val chars = CharBuffer.wrap(password)
        // Nur wenn nötig, denn der String dabei lässt sich nicht löschen.
        if (Normalizer.isNormalized(chars, Normalizer.Form.NFC)) {
            return PBEKeySpec(password, salt, iterations, KEY_BITS)
        }
        val normalized = Normalizer.normalize(chars, Normalizer.Form.NFC).toCharArray()
        try {
            return PBEKeySpec(normalized, salt, iterations, KEY_BITS)
        } finally {
            normalized.fill('\u0000')
        }
    }
}
