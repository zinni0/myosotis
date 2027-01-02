package io.github.zinni0.myosotis.app

import java.nio.ByteBuffer
import java.text.Normalizer
import java.util.Base64

/** Gezählt in Zeichen der NFC-Form, so wie das Passwort auch in den Schlüssel eingeht. */
const val MIN_PASSWORD_LENGTH = 16

/** Token für das Daten-Repo und Passwort der Verschlüsselung. Bewusst keine `data class` wegen `toString`. */
class Credentials(
    val token: String,
    val password: CharArray,
)

enum class SyncSetup { NONE, READY, UNREADABLE }

sealed interface StoredCredentials {
    data object Missing : StoredCredentials

    /** Gespeichert, aber nicht mehr lesbar. Sie müssen neu eingegeben werden. */
    data object Unreadable : StoredCredentials

    class Available(
        val credentials: Credentials,
    ) : StoredCredentials
}

enum class CredentialProblem { TOKEN_MISSING, PASSWORD_TOO_SHORT, PASSWORDS_DIFFER, SAVE_FAILED }

/** Verschlüsselt mit einem Schlüssel, der das Gerät nicht verlässt. `null`, wenn es nicht gelingt. */
interface SecretBox {
    fun seal(plain: ByteArray): ByteArray?

    fun open(sealed: ByteArray): ByteArray?
}

/** Ablage für den verschlüsselten Wert. */
interface SealedStorage {
    fun read(): String?

    /** `null` entfernt den Wert. */
    fun write(value: String?): Boolean
}

fun credentialProblem(
    token: String,
    password: String,
    repeated: String,
): CredentialProblem? {
    val normalized = nfc(password)
    return when {
        token.isBlank() -> CredentialProblem.TOKEN_MISSING
        normalized.codePointCount(0, normalized.length) < MIN_PASSWORD_LENGTH -> CredentialProblem.PASSWORD_TOO_SHORT
        normalized != nfc(repeated) -> CredentialProblem.PASSWORDS_DIFFER
        else -> null
    }
}

private fun nfc(text: String) = Normalizer.normalize(text, Normalizer.Form.NFC)

/** Die Zugangsdaten für den Abgleich, beide zusammen in einem verschlüsselten Wert. */
class CredentialStore(
    private val box: SecretBox,
    private val storage: SealedStorage,
) {
    /** Wer das Passwort aus dem Ergebnis benutzt hat, überschreibt das Array danach. */
    fun read(): StoredCredentials =
        synchronized(lock) {
            val stored = storage.read() ?: return StoredCredentials.Missing
            val plain = decode(stored)?.let(box::open) ?: return StoredCredentials.Unreadable
            val credentials = unpack(plain)
            plain.fill(0)
            credentials?.let { StoredCredentials.Available(it) } ?: StoredCredentials.Unreadable
        }

    fun setup(): SyncSetup =
        when (val stored = read()) {
            StoredCredentials.Missing -> SyncSetup.NONE
            StoredCredentials.Unreadable -> SyncSetup.UNREADABLE
            is StoredCredentials.Available -> SyncSetup.READY.also { stored.credentials.password.fill('\u0000') }
        }

    /** Speichert nur, was die Regeln erfüllt. `null` heißt gespeichert. */
    fun save(
        token: String,
        password: String,
        repeated: String,
    ): CredentialProblem? {
        credentialProblem(token, password, repeated)?.let { return it }
        val plain = pack(token.trim(), nfc(password))
        val saved = synchronized(lock) { box.seal(plain)?.let { storage.write(encode(it)) } ?: false }
        plain.fill(0)
        return if (saved) null else CredentialProblem.SAVE_FAILED
    }

    fun remove(): Boolean = synchronized(lock) { storage.write(null) }

    private fun encode(bytes: ByteArray) = Base64.getEncoder().encodeToString(bytes)

    private fun decode(text: String): ByteArray? =
        try {
            Base64.getDecoder().decode(text)
        } catch (_: IllegalArgumentException) {
            null
        }

    /** Länge des Tokens, Token, Passwort. */
    private fun pack(
        token: String,
        password: String,
    ): ByteArray {
        val first = token.toByteArray()
        val second = password.toByteArray()
        return ByteBuffer
            .allocate(Int.SIZE_BYTES + first.size + second.size)
            .putInt(first.size)
            .put(first)
            .put(second)
            .array()
    }

    private fun unpack(plain: ByteArray): Credentials? {
        if (plain.size < Int.SIZE_BYTES) return null
        val length = ByteBuffer.wrap(plain).getInt()
        if (length !in 0..plain.size - Int.SIZE_BYTES) return null
        val end = Int.SIZE_BYTES + length
        val token = plain.decodeToString(Int.SIZE_BYTES, end)
        val chars = Charsets.UTF_8.decode(ByteBuffer.wrap(plain, end, plain.size - end))
        val password = CharArray(chars.remaining()).also { chars.get(it) }
        if (chars.hasArray()) chars.array().fill('\u0000')
        return Credentials(token, password)
    }

    private companion object {
        val lock = Any()
    }
}
