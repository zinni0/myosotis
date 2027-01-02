package io.github.zinni0.myosotis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI

class HttpsTransportTest {
    private class FakeConnection(
        uri: URI,
        private val status: Int,
        private val body: ByteArray,
    ) : HttpURLConnection(uri.toURL()) {
        val sent = ByteArrayOutputStream()
        val properties = mutableMapOf<String, String>()
        var disconnected = false

        override fun connect() = Unit

        override fun disconnect() {
            disconnected = true
        }

        override fun usingProxy() = false

        override fun getResponseCode() = status

        override fun getInputStream() = ByteArrayInputStream(body)

        override fun getErrorStream() = ByteArrayInputStream(body)

        override fun getOutputStream() = sent

        override fun setRequestProperty(
            key: String,
            value: String,
        ) {
            properties[key] = value
        }
    }

    private lateinit var connection: FakeConnection

    private fun transport(
        status: Int = 200,
        body: ByteArray = "ok".toByteArray(),
    ) = HttpsTransport { FakeConnection(it, status, body).also { created -> connection = created } }

    @Test
    fun `requests go to the API over https, without redirects and with time limits`() {
        val request = HttpRequest("PUT", "/user", mapOf("Authorization" to "x"), "hallo".toByteArray())

        val response = transport(status = 302).send(request)

        assertEquals(302, response.status)
        assertEquals("https://api.github.com/user", connection.url.toString())
        assertFalse(connection.instanceFollowRedirects)
        assertTrue(connection.connectTimeout > 0 && connection.readTimeout > 0)
        assertEquals("PUT", connection.requestMethod)
        assertEquals(mapOf("Authorization" to "x"), connection.properties)
        assertEquals("hallo", connection.sent.toString())
        assertTrue(connection.disconnected)
    }

    @Test
    fun `the body of an error is read`() {
        assertEquals("ok", transport(status = 404).send(HttpRequest("GET", "/x", emptyMap())).body.decodeToString())
    }

    @Test
    fun `a huge response is rejected`() {
        val transport = transport(body = ByteArray(MAX_FILE_BYTES * 2))

        val error = assertThrows(SyncException::class.java) { transport.send(HttpRequest("GET", "/x", emptyMap())) }

        assertEquals(SyncFailure.TOO_LARGE, error.failure)
    }

    @Test
    fun `the host cannot be changed through the path`() {
        assertThrows(IllegalArgumentException::class.java) {
            transport().send(HttpRequest("GET", "@evil.example/x", emptyMap()))
        }
    }
}
