package io.github.zinni0.myosotis.core

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.util.Base64

const val DATA_REPOSITORY = "myosotis-daten"
private const val DATA_FILE = "tasks.json"

private const val UNPROCESSABLE = 422

/** Zeichen, die ein Token haben darf. Andere landeten in der Fehlermeldung der Verbindung. */
private val TOKEN_CHARACTERS = '!'..'~'
private val LOGIN = Regex("[A-Za-z0-9_-]+")
private val SHA = Regex("[0-9a-f]+")

/**
 * Die `tasks.json` in [DATA_REPOSITORY] über die GitHub Contents API. Der Besitzer ist
 * der des Tokens. Gelesen und geschrieben wird nur, solange das Repo privat ist.
 */
class GitHubStore(
    private val token: String,
    private val transport: HttpTransport = HttpsTransport(),
) : RemoteStore {
    private var repository: String? = null

    private var repositoryId: String? = null

    override fun id(): String = repositoryId ?: privateRepository().let { checkNotNull(repositoryId) }

    override fun read(): RemoteFile? {
        val response = send("GET", "${privateRepository()}/contents/$DATA_FILE")
        if (response.status == HttpURLConnection.HTTP_NOT_FOUND) return null
        val file = parse(expectOk(response))
        if (file.text("type") != "file") throw SyncException(SyncFailure.DAMAGED)
        val size = (file["size"] as? JsonPrimitive)?.longOrNull ?: throw SyncException(SyncFailure.SERVER)
        if (size > MAX_FILE_BYTES) throw SyncException(SyncFailure.TOO_LARGE)
        val sha = file.text("sha")?.takeIf(SHA::matches) ?: throw SyncException(SyncFailure.SERVER)
        // Über 1 MB liefert die Contents API den Inhalt nicht mit.
        val encoded = if (file.text("encoding") == "base64") file else blob(sha)
        return RemoteFile(decode(encoded.text("content")), sha)
    }

    override fun write(
        content: ByteArray,
        previous: String?,
    ): Boolean {
        val body =
            buildJsonObject {
                put("message", "tasks: sync")
                put("content", Base64.getEncoder().encodeToString(content))
                previous?.let { put("sha", it) }
            }
        val path = "${repository ?: privateRepository()}/contents/$DATA_FILE"
        val response = send("PUT", path, body.toString().toByteArray())
        return when (response.status) {
            HttpURLConnection.HTTP_OK, HttpURLConnection.HTTP_CREATED -> true

            // 422: ohne `sha` angelegt, obwohl es die Datei inzwischen gibt.
            HttpURLConnection.HTTP_CONFLICT, UNPROCESSABLE -> false

            // Fehlt das Schreibrecht, antwortet GitHub auch mit 404.
            HttpURLConnection.HTTP_NOT_FOUND -> throw SyncException(SyncFailure.ACCESS_DENIED)

            else -> throw SyncException(failureOf(response.status))
        }
    }

    private fun privateRepository(): String {
        val path = "/repos/${login()}/$DATA_REPOSITORY"
        val response = send("GET", path)
        // 301: umbenannt.
        if (response.status in setOf(HttpURLConnection.HTTP_NOT_FOUND, HttpURLConnection.HTTP_MOVED_PERM)) {
            throw SyncException(SyncFailure.REPOSITORY_MISSING)
        }
        val found = parse(expectOk(response))
        val private = (found["private"] as? JsonPrimitive)?.booleanOrNull
        if (private != true) throw SyncException(SyncFailure.REPOSITORY_PUBLIC)
        val id = (found["id"] as? JsonPrimitive)?.longOrNull ?: throw SyncException(SyncFailure.SERVER)
        repositoryId = id.toString()
        return path.also { repository = it }
    }

    private fun login(): String =
        parse(expectOk(send("GET", "/user"))).text("login")?.takeIf(LOGIN::matches)
            ?: throw SyncException(SyncFailure.SERVER)

    private fun blob(sha: String): JsonObject {
        val path = repository ?: privateRepository()
        return parse(expectOk(send("GET", "$path/git/blobs/$sha")))
    }

    private fun send(
        method: String,
        path: String,
        body: ByteArray? = null,
    ): HttpResponse {
        if (token.isEmpty() || token.any { it !in TOKEN_CHARACTERS }) throw SyncException(SyncFailure.TOKEN_REJECTED)
        val headers =
            mapOf(
                "Authorization" to "Bearer $token",
                "Accept" to "application/vnd.github+json",
                "X-GitHub-Api-Version" to "2022-11-28",
                "User-Agent" to "myosotis",
            )
        return try {
            transport.send(HttpRequest(method, path, headers, body))
        } catch (_: IOException) {
            throw SyncException(SyncFailure.OFFLINE)
        }
    }

    private fun expectOk(response: HttpResponse): ByteArray {
        if (response.status != HttpURLConnection.HTTP_OK) throw SyncException(failureOf(response.status))
        return response.body
    }

    private fun failureOf(status: Int) =
        when (status) {
            HttpURLConnection.HTTP_UNAUTHORIZED -> SyncFailure.TOKEN_REJECTED
            HttpURLConnection.HTTP_FORBIDDEN -> SyncFailure.ACCESS_DENIED
            else -> SyncFailure.SERVER
        }

    private fun parse(body: ByteArray): JsonObject =
        try {
            Json.parseToJsonElement(body.decodeToString()) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: throw SyncException(SyncFailure.SERVER)

    private fun JsonObject.text(name: String): String? = (get(name) as? JsonPrimitive)?.contentOrNull

    private fun decode(content: String?): ByteArray =
        try {
            // Mit Zeilenumbrüchen.
            Base64.getMimeDecoder().decode(content ?: throw SyncException(SyncFailure.SERVER))
        } catch (_: IllegalArgumentException) {
            throw SyncException(SyncFailure.SERVER)
        }
}
