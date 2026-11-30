package com.c0replayer.core.network.http

import com.c0replayer.core.common.AppError
import com.c0replayer.core.network.TestSupport
import com.c0replayer.core.network.TestSupport.jsonResponse
import com.c0replayer.core.network.TestSupport.requireError
import com.c0replayer.core.network.json.C0reNetworkJson
import com.c0replayer.core.network.json.FlexibleIntSerializer
import com.c0replayer.core.network.json.FlexibleStringListSerializer
import com.google.common.truth.Truth.assertThat
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class NetworkErrorMapperTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `http codes werden fachlich gemappt`() {
        assertThat(NetworkErrorMapper.fromHttpCode(401)).isInstanceOf(AppError.Unauthorized::class.java)
        assertThat(NetworkErrorMapper.fromHttpCode(403)).isInstanceOf(AppError.Unauthorized::class.java)
        assertThat(NetworkErrorMapper.fromHttpCode(404)).isInstanceOf(AppError.NotFound::class.java)
        val http = NetworkErrorMapper.fromHttpCode(500)
        assertThat(http).isInstanceOf(AppError.Http::class.java)
        assertThat((http as AppError.Http).code).isEqualTo(500)
    }

    @Test
    fun `exceptions werden gemappt und Meldungen geschwaerzt`() {
        assertThat(NetworkErrorMapper.fromThrowable(SocketTimeoutException("x"))).isInstanceOf(AppError.Timeout::class.java)
        assertThat(NetworkErrorMapper.fromThrowable(UnknownHostException("x"))).isInstanceOf(AppError.Network::class.java)
        assertThat(NetworkErrorMapper.fromThrowable(SerializationException("token=geheim"))).isInstanceOf(AppError.Parse::class.java)
        val io = NetworkErrorMapper.fromThrowable(IOException("failed http://h.example.invalid/live/user1/pw1/1.ts?password=pw1"))
        assertThat(io).isInstanceOf(AppError.Network::class.java)
        assertThat(io.message).doesNotContain("pw1")
        assertThat(io.message).doesNotContain("user1")
    }

    @Test
    fun `safeNetworkCall mappt HTTP-Status 401 404 500 aus echten Antworten`() = runBlocking {
        val engine = HttpEngine(TestSupport.okHttp, TestSupport.json)
        val url = okhttp3.HttpUrl.Builder().scheme("http").host(server.hostName).port(server.port).addPathSegment("x").build()
        val expected = listOf(
            401 to AppError.Unauthorized::class.java,
            404 to AppError.NotFound::class.java,
            500 to AppError.Http::class.java,
        )
        for ((code, type) in expected) {
            server.enqueue(jsonResponse("{}", code))
            val error = safeNetworkCall(TestSupport.io) {
                engine.getJson(url, kotlinx.serialization.json.JsonElement.serializer())
            }.requireError()
            assertThat(error).isInstanceOf(type)
        }
    }

    @Test
    fun `verbindungsabbruch ergibt Network-Fehler`() = runBlocking {
        server.enqueue(jsonResponse("{}").setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        val engine = HttpEngine(TestSupport.okHttp, TestSupport.json)
        val error = safeNetworkCall(TestSupport.io) {
            engine.getJson(okhttp3.HttpUrl.Builder().scheme("http").host(server.hostName).port(server.port).build(),
                kotlinx.serialization.json.JsonElement.serializer())
        }.requireError()
        assertThat(error).isInstanceOf(AppError.Network::class.java)
    }

    @Test
    fun `CancellationException wird weitergeworfen`() {
        assertThrows(CancellationException::class.java) {
            runBlocking { safeNetworkCall(TestSupport.io) { throw CancellationException("abbruch") } }
        }
    }

    @Test
    fun `redactor schwaerzt Query, Userinfo und Xtream-Pfade`() {
        val text = "GET http://alice:secret@h.example.invalid/movie/bob/pw/9.mp4?api_key=k1&X-Plex-Token=t1&x=1"
        val redacted = UrlRedactor.redact(text)
        assertThat(redacted).doesNotContain("secret")
        assertThat(redacted).doesNotContain("bob/pw")
        assertThat(redacted).doesNotContain("k1")
        assertThat(redacted).doesNotContain("t1")
        assertThat(redacted).contains("x=1")
        assertThat(redacted).contains("/movie/***/***/9.mp4")
    }

    @Test
    fun `redactor schwaerzt Xtream-Kurzform mit genau drei Pfadsegmenten`() {
        assertThat(UrlRedactor.redact("Fehler bei http://h.example.invalid:8080/bob/pw123/4711.ts beim Laden"))
            .isEqualTo("Fehler bei http://h.example.invalid:8080/***/***/4711.ts beim Laden")
        assertThat(UrlRedactor.redact("https://h.example.invalid/bob/pw123/42")).isEqualTo("https://h.example.invalid/***/***/42")
        assertThat(UrlRedactor.redact("https://h.example.invalid/bob/pw123/42.m3u8?x=1")).isEqualTo("https://h.example.invalid/***/***/42.m3u8?x=1")
        // Mehr oder weniger Segmente bzw. nicht-numerisches Ende bleiben unverändert.
        listOf(
            "https://h.example.invalid/a/b/c/42",
            "https://h.example.invalid/a/42.ts",
            "https://h.example.invalid/a/b/name.ts",
            "https://h.example.invalid/a/b/42/extra",
        ).forEach { assertThat(UrlRedactor.redact(it)).isEqualTo(it) }
    }

    @Serializable
    private data class Flex(
        @Serializable(FlexibleIntSerializer::class) val a: Int? = null,
        @Serializable(FlexibleIntSerializer::class) val b: Int? = null,
        @Serializable(FlexibleIntSerializer::class) val c: Int? = null,
        @Serializable(FlexibleIntSerializer::class) val d: Int? = null,
        @Serializable(FlexibleStringListSerializer::class) val list: List<String> = emptyList(),
    )

    @Test
    fun `flexible serializer vertragen String, Zahl, leer und null`() {
        val flex = C0reNetworkJson.default.decodeFromString(
            Flex.serializer(),
            """{"a":"12","b":7,"c":"","d":null,"list":"single"}""",
        )
        assertThat(flex).isEqualTo(Flex(a = 12, b = 7, c = null, d = null, list = listOf("single")))
    }
}
