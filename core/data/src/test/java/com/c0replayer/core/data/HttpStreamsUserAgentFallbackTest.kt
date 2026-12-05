package com.c0replayer.core.data

import com.c0replayer.core.data.sync.HttpStreams
import com.google.common.truth.Truth.assertThat
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

/** Playlist-/EPG-Abruf: bei 403 wird der nächste User-Agent der Liste versucht. */
class HttpStreamsUserAgentFallbackTest {
    private val server = MockWebServer()
    private val seen = mutableListOf<String?>()
    private var allowed: String? = "Second/2"
    private var rejectCode = 403
    private val http = HttpStreams(OkHttpClient())

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val ua = request.getHeader("User-Agent")
                seen += ua
                return if (ua == allowed) MockResponse().setBody("OK") else MockResponse().setResponseCode(rejectCode)
            }
        }
        server.start()
    }

    @After
    fun tearDown() = server.shutdown()

    private fun read(userAgent: String?): String =
        http.open(server.url("/list.m3u").toString(), userAgent, { null }) { it.readBytes().decodeToString() }

    @Test
    fun forbiddenFirstAgentFallsBackToNext() {
        assertThat(read("First/1\nSecond/2")).isEqualTo("OK")
        assertThat(seen).containsExactly("First/1", "Second/2").inOrder()
    }

    @Test
    fun firstSuccessfulAgentStopsTheChain() {
        allowed = "First/1"
        assertThat(read("First/1\nSecond/2")).isEqualTo("OK")
        assertThat(seen).containsExactly("First/1")
    }

    @Test
    fun allAgentsRejectedThrowsStatusOfLastAttempt() {
        allowed = "None/0"
        val error = assertThrows(HttpStreams.HttpStatusException::class.java) { read("A/1\nB/2") }
        assertThat(error.code).isEqualTo(403)
        assertThat(seen).containsExactly("A/1", "B/2").inOrder()
    }

    @Test
    fun nonRetryStatusDoesNotTryNextAgent() {
        rejectCode = 404
        assertThrows(HttpStreams.HttpStatusException::class.java) { read("A/1\nSecond/2") }
        assertThat(seen).containsExactly("A/1")
    }

    @Test
    fun badRequestAndNotAcceptableTriggerFallbackForPlaylists() {
        rejectCode = 406
        assertThat(read("A/1\nSecond/2")).isEqualTo("OK")
    }
}
