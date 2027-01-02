package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException
import java.util.Base64

private const val TOKEN = "github_pat_geheim"
private const val REPO = "/repos/wer/myosotis-daten"
private const val FILE = "$REPO/contents/tasks.json"

private val CONTENT = byteArrayOf(1, 2, 3)

class GitHubStoreTest {
    private val requests = mutableListOf<HttpRequest>()
    private val responses =
        mutableMapOf(
            "GET /user" to response(200, """{"login":"wer"}"""),
            "GET $REPO" to response(200, """{"private":true,"id":42}"""),
        )
    private var offline = false

    private val store =
        GitHubStore(TOKEN) {
            requests += it
            if (offline) throw IOException("Netz $TOKEN")
            responses["${it.method} ${it.path}"] ?: response(404, "{}")
        }

    private fun response(
        status: Int,
        body: String,
    ) = HttpResponse(status, body.toByteArray())

    private fun encoded() = Base64.getEncoder().encodeToString(CONTENT)

    private fun file(
        encoding: String = "base64",
        content: String = encoded() + "\\n",
        size: Long = 3,
    ) = response(200, """{"type":"file","sha":"abc1","size":$size,"encoding":"$encoding","content":"$content"}""")

    private fun failure(action: () -> Unit): SyncFailure {
        val error = assertThrows(SyncException::class.java) { action() }
        assertFalse(error.stackTraceToString().contains(TOKEN))
        return error.failure
    }

    @Test
    fun `the file is read from the repository of the token owner`() {
        responses["GET $FILE"] = file()

        val read = store.read()!!

        assertArrayEquals(CONTENT, read.content)
        assertEquals("abc1", read.revision)
        assertEquals(listOf("/user", REPO, FILE), requests.map { it.path })
        assertEquals("42", store.id())
        assertTrue(requests.all { it.headers["Authorization"] == "Bearer $TOKEN" })
    }

    @Test
    fun `a large file comes from the blob`() {
        responses["GET $FILE"] = file(encoding = "none", content = "")
        responses["GET $REPO/git/blobs/abc1"] = response(200, """{"content":"${encoded()}"}""")

        assertArrayEquals(CONTENT, store.read()!!.content)
    }

    @Test
    fun `a missing file is no failure`() {
        assertNull(store.read())
    }

    @Test
    fun `writing sends the previous revision`() {
        responses["PUT $FILE"] = response(200, "{}")

        assertTrue(store.write(CONTENT, "abc1"))

        val body = requests.last().body!!.decodeToString()
        assertEquals("""{"message":"tasks: sync","content":"${encoded()}","sha":"abc1"}""", body)
    }

    @Test
    fun `creating sends none, a conflict is reported`() {
        responses["PUT $FILE"] = response(201, "{}")
        assertTrue(store.write(CONTENT, null))
        assertFalse(
            requests
                .last()
                .body!!
                .decodeToString()
                .contains("sha"),
        )

        listOf(409, 422).forEach {
            responses["PUT $FILE"] = response(it, "{}")
            assertFalse(store.write(CONTENT, null))
        }
    }

    @Test
    fun `nothing is read from or written to a public repository`() {
        responses["GET $REPO"] = response(200, """{"private":false}""")

        assertEquals(SyncFailure.REPOSITORY_PUBLIC, failure { store.read() })
        assertEquals(SyncFailure.REPOSITORY_PUBLIC, failure { store.write(CONTENT, null) })
        assertTrue(requests.none { it.method == "PUT" })
    }

    @Test
    fun `failures are told apart`() {
        responses["GET /user"] = response(401, "{}")
        assertEquals(SyncFailure.TOKEN_REJECTED, failure { store.read() })
        responses["GET /user"] = response(403, "{}")
        assertEquals(SyncFailure.ACCESS_DENIED, failure { store.read() })
        responses["GET /user"] = response(503, "{}")
        assertEquals(SyncFailure.SERVER, failure { store.read() })
        responses["GET /user"] = response(200, """{"login":"../x"}""")
        assertEquals(SyncFailure.SERVER, failure { store.read() })
        responses["GET /user"] = response(200, """{"login":"wer"}""")

        responses["GET $REPO"] = response(404, "{}")
        assertEquals(SyncFailure.REPOSITORY_MISSING, failure { store.read() })
        responses["GET $REPO"] = response(301, "")
        assertEquals(SyncFailure.REPOSITORY_MISSING, failure { store.read() })
        responses["GET $REPO"] = response(200, """{"private":true,"id":42}""")

        responses["GET $FILE"] = file(size = MAX_FILE_BYTES + 1L)
        assertEquals(SyncFailure.TOO_LARGE, failure { store.read() })
        responses["GET $FILE"] = response(200, "[]")
        assertEquals(SyncFailure.SERVER, failure { store.read() })
        responses["PUT $FILE"] = response(404, "{}")
        assertEquals(SyncFailure.ACCESS_DENIED, failure { store.write(CONTENT, null) })

        offline = true
        assertEquals(SyncFailure.OFFLINE, failure { store.read() })
    }

    @Test
    fun `a token that cannot be a header is rejected without being sent`() {
        val broken = GitHubStore("$TOKEN\nX: y") { error("gesendet") }

        assertEquals(SyncFailure.TOKEN_REJECTED, failure { broken.read() })
    }
}
