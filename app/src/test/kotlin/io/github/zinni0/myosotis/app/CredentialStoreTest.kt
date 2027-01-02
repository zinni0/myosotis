package io.github.zinni0.myosotis.app

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
        assertEquals(SyncSetup.NONE, store.setup())
    }

    @Test
    fun `the stored value does not contain the secrets`() {
        store.save("token", PASSWORD, PASSWORD)
        val raw = Base64.getDecoder().decode(storage.value).decodeToString()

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
        val noLength = box.seal(byteArrayOf(1))!!
        val wrongLength = box.seal(byteArrayOf(0, 0, 0, 9, 1))!!
        val encoder = Base64.getEncoder()

        listOf("kein Base64 !", "", encoder.encodeToString(noLength), encoder.encodeToString(wrongLength)).forEach {
            storage.value = it
            assertEquals(StoredCredentials.Unreadable, store.read(), it)
        }
    }

    @Test
    fun `a lost key asks for a new entry`() {
        store.save("token", PASSWORD, PASSWORD)
        box.key = 0x11

        assertEquals(SyncSetup.UNREADABLE, store.setup())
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

    private fun problem(password: String) = credentialProblem("token", password, password)
}
