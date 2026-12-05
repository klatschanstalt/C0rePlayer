package com.c0replayer.core.network.cast

import com.google.common.truth.Truth.assertThat
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.util.concurrent.TimeUnit
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class HeaderRelayTest {
    private lateinit var upstream: MockWebServer
    private lateinit var other: MockWebServer
    private lateinit var relay: HeaderRelay

    @Before
    fun setUp() {
        upstream = MockWebServer().apply { start(InetAddress.getByName("127.0.0.1"), 0) }
        other = MockWebServer().apply { start(InetAddress.getByName("127.0.0.1"), 0) }
        relay = HeaderRelay(addressProvider = { InetAddress.getByName("127.0.0.1") })
        assertThat(relay.start()).isTrue()
    }

    @After
    fun tearDown() {
        relay.stop()
        upstream.shutdown()
        other.shutdown()
    }

    private class Reply(val code: Int, val body: String, val headers: Map<String, String>)

    private fun get(url: String, method: String = "GET", headers: Map<String, String> = emptyMap()): Reply {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 5000
        c.readTimeout = 5000
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        val code = c.responseCode
        val stream = if (code >= 400) c.errorStream else c.inputStream
        val body = stream?.readBytes()?.toString(Charsets.UTF_8).orEmpty()
        val h = c.headerFields.filterKeys { it != null }.mapKeys { it.key.lowercase() }.mapValues { it.value.first() }
        c.disconnect()
        return Reply(code, body, h)
    }

    @Test
    fun `sets user agent and referrer upstream`() {
        upstream.enqueue(MockResponse().setBody("video"))
        val url = relay.register(upstream.url("/live/1.mp4").toString(), "UA-Test/1", "https://ref.example/")!!
        val reply = get(url)
        assertThat(reply.code).isEqualTo(200)
        assertThat(reply.body).isEqualTo("video")
        val recorded = upstream.takeRequest(5, TimeUnit.SECONDS)!!
        assertThat(recorded.getHeader("User-Agent")).isEqualTo("UA-Test/1")
        assertThat(recorded.getHeader("Referer")).isEqualTo("https://ref.example/")
        assertThat(recorded.path).isEqualTo("/live/1.mp4")
    }

    @Test
    fun `keeps query of registered url`() {
        upstream.enqueue(MockResponse().setBody("x"))
        val url = relay.register(upstream.url("/v/a.mp4?auth=abc").toString(), "UA", null)!!
        get(url)
        assertThat(upstream.takeRequest(5, TimeUnit.SECONDS)!!.path).isEqualTo("/v/a.mp4?auth=abc")
    }

    @Test
    fun `forwards range request and partial response headers`() {
        upstream.enqueue(
            MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes 2-5/10")
                .setHeader("Accept-Ranges", "bytes").setHeader("Content-Type", "video/mp4").setBody("cdef"),
        )
        val url = relay.register(upstream.url("/m.mp4").toString(), "UA", null)!!
        val reply = get(url, headers = mapOf("Range" to "bytes=2-5"))
        assertThat(reply.code).isEqualTo(206)
        assertThat(reply.body).isEqualTo("cdef")
        assertThat(reply.headers["content-range"]).isEqualTo("bytes 2-5/10")
        assertThat(reply.headers["accept-ranges"]).isEqualTo("bytes")
        assertThat(reply.headers["access-control-allow-origin"]).isEqualTo("*")
        assertThat(upstream.takeRequest(5, TimeUnit.SECONDS)!!.getHeader("Range")).isEqualTo("bytes=2-5")
    }

    @Test
    fun `head request returns headers without body`() {
        upstream.enqueue(MockResponse().setHeader("Content-Length", "5").setHeader("Content-Type", "video/mp4"))
        val url = relay.register(upstream.url("/m.mp4").toString(), "UA", null)!!
        val reply = get(url, method = "HEAD")
        assertThat(reply.code).isEqualTo(200)
        assertThat(reply.body).isEmpty()
        assertThat(upstream.takeRequest(5, TimeUnit.SECONDS)!!.method).isEqualTo("HEAD")
    }

    @Test
    fun `rewrites hls playlist and extends allowlist`() {
        val otherSegment = other.url("/seg/x.ts").toString()
        val playlist = """
            #EXTM3U
            #EXT-X-KEY:METHOD=AES-128,URI="key.bin"
            #EXTINF:4,
            seg1.ts
            #EXTINF:4,
            /abs/seg2.ts
            #EXTINF:4,
            $otherSegment
        """.trimIndent()
        upstream.enqueue(MockResponse().setHeader("Content-Type", "application/vnd.apple.mpegurl").setBody(playlist))
        val url = relay.register(upstream.url("/hls/index.m3u8").toString(), "UA-HLS", "https://r/")!!
        val reply = get(url)
        assertThat(reply.code).isEqualTo(200)
        val lines = reply.body.lines()
        val relayHost = URI(url).let { "${it.host}:${it.port}" }
        assertThat(reply.body).doesNotContain("seg1.ts\n")
        assertThat(lines.filter { it.startsWith("http") }).hasSize(3)
        assertThat(lines.filter { it.startsWith("http") }.all { it.contains(relayHost) }).isTrue()
        assertThat(lines[1]).startsWith("#EXT-X-KEY:METHOD=AES-128,URI=\"http://$relayHost/")

        // Segment auf fremdem Host (nur durch Umschreibung bekannt) wird abgerufen, Header gesetzt.
        other.enqueue(MockResponse().setBody("SEG"))
        val segUrl = lines.last { it.startsWith("http") }
        assertThat(get(segUrl).body).isEqualTo("SEG")
        assertThat(other.takeRequest(5, TimeUnit.SECONDS)!!.getHeader("User-Agent")).isEqualTo("UA-HLS")

        // Relative URI wurde gegen die Playlist aufgeloest.
        upstream.takeRequest(5, TimeUnit.SECONDS)
        upstream.enqueue(MockResponse().setBody("TS"))
        assertThat(get(lines[3]).body).isEqualTo("TS")
        assertThat(upstream.takeRequest(5, TimeUnit.SECONDS)!!.path).isEqualTo("/hls/seg1.ts")
    }

    @Test
    fun `wrong token and foreign host are forbidden`() {
        val url = relay.register(upstream.url("/a.mp4").toString(), "UA", null)!!
        val bad = url.replace(Regex("/[0-9a-f]{32}/"), "/${"0".repeat(32)}/")
        assertThat(get(bad).code).isEqualTo(403)

        val foreign = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString("http://203.0.113.9:81/x".toByteArray())
        assertThat(get("$url?u=$foreign").code).isEqualTo(403)
        assertThat(upstream.requestCount).isEqualTo(0)
    }

    @Test
    fun `upstream failure yields 502`() {
        val dead = MockWebServer().apply { start(InetAddress.getByName("127.0.0.1"), 0) }
        val deadUrl = dead.url("/x.mp4").toString()
        dead.shutdown()
        val url = relay.register(deadUrl, "UA", null)!!
        assertThat(get(url).code).isEqualTo(502)
    }

    @Test
    fun `stop closes the port and is idempotent`() {
        val url = relay.register(upstream.url("/a.mp4").toString(), "UA", null)!!
        val uri = URI(url)
        relay.stop()
        relay.stop()
        assertThat(relay.isRunning).isFalse()
        assertThat(relay.register("http://127.0.0.1/x", "UA", null)).isNull()
        // Freigabe des Ports über erneutes Binden prüfen: Ein Verbindungsversuch auf einen freien Port im
        // Ephemeral-Bereich kann unter Linux per TCP-Self-Connect gelingen und den Test sporadisch rot machen.
        val rebound = runCatching {
            java.net.ServerSocket(uri.port, 1, java.net.InetAddress.getByName(uri.host)).close()
        }.isSuccess
        assertThat(rebound).isTrue()
    }

    @Test
    fun `start without lan address fails`() {
        val none = HeaderRelay(addressProvider = { null })
        assertThat(none.start()).isFalse()
        assertThat(none.isRunning).isFalse()
    }

    @Test
    fun `needsRelay only for custom user agent or referrer`() {
        assertThat(HeaderRelay.needsRelay(null, null)).isFalse()
        assertThat(HeaderRelay.needsRelay("  ", "")).isFalse()
        assertThat(HeaderRelay.needsRelay("Std/1", null, "Std/1")).isFalse()
        assertThat(HeaderRelay.needsRelay("Other/2", null, "Std/1")).isTrue()
        assertThat(HeaderRelay.needsRelay(null, "https://r/")).isTrue()
    }

    @Test
    fun `lan address picks site local ipv4 only`() {
        val loop = InetAddress.getByName("127.0.0.1")
        val publicIp = InetAddress.getByName("8.8.8.8")
        val lan = InetAddress.getByName("192.168.1.20")
        assertThat(LanAddress.pick(listOf(loop, publicIp, lan))).isEqualTo(lan)
        assertThat(LanAddress.pick(listOf(loop, publicIp))).isNull()
    }
}
