package io.github.zinni0.myosotis.app

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Base64

private const val PASSWORD = "sechzehn Zeichen"

class CredentialStoreTest {
    private val box = FakeBox()
    private val storage = FakeStorage()
    private val store = CredentialStore(box, storage)

    private fun available() = (store.read() as StoredCredentials.Available).credentials

    @Test
    fun `the password needs sixteen characters after normalizing`() {
        val decomposed = "a\u0308"

        assertEquals(CredentialProblem.PASSWORD_TOO_SHORT, problem("a".repeat(15)))
        assertNull(problem("a".repeat(16)))
        assertEquals(CredentialProblem.PASSWORD_TOO_SHORT, problem(decomposed.repeat(15)))
        assertNull(problem(decomposed.repeat(16)))
        // Ein Zeichen außerhalb der BMP zählt einmal.
        assertEquals(CredentialProblem.PASSWORD_TOO_SHORT, problem("\uD83C\uDF3C".repeat(8)))
    }

    @Test
    fun `token and repetition are checked`() {
        assertEquals(CredentialProblem.TOKEN_MISSING, credentialProblem("  ", PASSWORD, PASSWORD))
        assertEquals(CredentialProblem.PASSWORDS_DIFFER, credentialProblem("token", PASSWORD, "$PASSWORD!"))
        assertNull(credentialProblem("token", "ä".repeat(16), "a\u0308".repeat(16)))
    }

    @Test
    fun `nothing is stored at first`() {
        assertEquals(StoredCredentials.Missing, store.read())
        assertEquals(SyncSetup.NONE, store.setup())
    }

    @Test
    fun `saved credentials can be read again and removed`() {
        assertNull(store.save(" token ", "a\u0308".repeat(16), "ä".repeat(16)))

        assertEquals("token", available().token)
        assertArrayEquals("ä".repeat(16).toCharArray(), available().password)
        assertEquals(SyncSetup.READY, store.setup())
        assertTrue(store.remove())
        assertNull(storage.value)
        assertTrue(box.keys.isEmpty())
        assertEquals(SyncSetup.NONE, store.setup())
    }

    @Test
    fun `the stored value does not contain the secrets`() {
        store.save("token", PASSWORD, PASSWORD)
        val raw = Base64.getDecoder().decode(storage.value!!.substringAfter(':')).decodeToString()

        assertFalse("token" in raw)
        assertFalse(PASSWORD in raw)
    }

    @Test
    fun `rejected entries keep the old value`() {
        store.save("token", PASSWORD, PASSWORD)
        val before = storage.value

        assertEquals(CredentialProblem.PASSWORD_TOO_SHORT, store.save("neu", "kurz", "kurz"))
        assertEquals(before, storage.value)
    }

    @Test
    fun `unusable stored values ask for a new entry`() {
        val alias = "$KEY_PREFIX-test"
        val noLength = box.seal(alias, byteArrayOf(1))!!
        val noLengthKey = box.keys.getValue(alias)
        val wrongLength = box.seal("$alias-2", byteArrayOf(0, 0, 0, 9, 1))!!
        val encoder = Base64.getEncoder()

        assertEquals(noLengthKey, box.keys.getValue(alias))
        listOf(
            "ohne Trenner",
            "$alias:kein Base64 !",
            "$alias:",
            "$alias:${encoder.encodeToString(noLength)}",
            "$alias-2:${encoder.encodeToString(wrongLength)}",
        ).forEach {
            storage.value = it
            assertEquals(StoredCredentials.Unreadable, store.read(), it)
        }
    }

    @Test
    fun `a lost key asks for a new entry`() {
        store.save("token", PASSWORD, PASSWORD)
        box.keys.clear()

        assertEquals(SyncSetup.UNREADABLE, store.setup())
    }

    @Test
    fun `only the key of the stored value is kept`() {
        store.save("alt", PASSWORD, PASSWORD)
        val first = box.keys.keys.single()

        store.save("neu", PASSWORD, PASSWORD)

        assertEquals(storage.value!!.substringBefore(':'), box.keys.keys.single())
        assertNotEquals(first, box.keys.keys.single())
        assertEquals("neu", available().token)
    }

    @Test
    fun `failed encryption keeps the old credentials`() {
        store.save("alt", PASSWORD, PASSWORD)
        box.broken = true

        assertEquals(CredentialProblem.SAVE_FAILED, store.save("neu", PASSWORD, PASSWORD))

        box.broken = false
        assertEquals("alt", available().token)
        assertEquals(1, box.keys.size)
    }

    @Test
    fun `failing encryption or storage is reported`() {
        box.broken = true
        assertEquals(CredentialProblem.SAVE_FAILED, store.save("token", PASSWORD, PASSWORD))
        assertNull(storage.value)

        box.broken = false
        storage.failing = true
        assertEquals(CredentialProblem.SAVE_FAILED, store.save("token", PASSWORD, PASSWORD))
        assertFalse(store.remove())
    }

    @Test
    fun `a failed write leaves the old credentials`() {
        store.save("alt", PASSWORD, PASSWORD)
        storage.failing = true

        assertEquals(CredentialProblem.SAVE_FAILED, store.save("neu", PASSWORD, PASSWORD))
        assertEquals(storage.persisted, storage.value)
        assertEquals("alt", available().token)
        assertFalse(store.remove())
        assertEquals(storage.persisted, storage.value)
        assertEquals(SyncSetup.READY, store.setup())
    }

    private fun problem(password: String) = credentialProblem("token", password, password)
}
