package io.github.zinni0.myosotis.core

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI

const val GITHUB_API = "https://api.github.com"

private const val CONNECT_TIMEOUT_MILLIS = 15_000
private const val READ_TIMEOUT_MILLIS = 30_000

/** Reicht für eine Datei in [MAX_FILE_BYTES], in Base64 samt Zeilenumbrüchen. */
private const val MAX_RESPONSE_BYTES = MAX_FILE_BYTES / 2 * 3

/** [path] beginnt mit `/`, Ziel ist immer [GITHUB_API]. Bewusst keine `data class` wegen `toString`. */
class HttpRequest(
    val method: String,
    val path: String,
    val headers: Map<String, String>,
    val body: ByteArray? = null,
)

class HttpResponse(
    val status: Int,
    val body: ByteArray,
)

/** Wirft bei Netzfehlern eine `IOException`. */
fun interface HttpTransport {
    fun send(request: HttpRequest): HttpResponse
}

/** HTTPS an [GITHUB_API]. Weiterleitungen werden nicht verfolgt, sonst ginge das Token mit. */
class HttpsTransport(
    private val connect: (URI) -> HttpURLConnection = { it.toURL().openConnection() as HttpURLConnection },
) : HttpTransport {
    override fun send(request: HttpRequest): HttpResponse {
        require(request.path.startsWith("/")) { "Kein Pfad" }
        val connection = connect(URI.create(GITHUB_API + request.path))
        try {
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
            connection.readTimeout = READ_TIMEOUT_MILLIS
            connection.requestMethod = request.method
            request.headers.forEach(connection::setRequestProperty)
            request.body?.let { body ->
                connection.doOutput = true
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            val stream =
                if (status <
                    HttpURLConnection.HTTP_BAD_REQUEST
                ) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
            return HttpResponse(status, stream?.use(::readLimited) ?: ByteArray(0))
        } finally {
            connection.disconnect()
        }
    }

    private fun readLimited(stream: InputStream): ByteArray {
        val content = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) return content.toByteArray()
            if (content.size() + count > MAX_RESPONSE_BYTES) throw SyncException(SyncFailure.TOO_LARGE)
            content.write(buffer, 0, count)
        }
    }
}
