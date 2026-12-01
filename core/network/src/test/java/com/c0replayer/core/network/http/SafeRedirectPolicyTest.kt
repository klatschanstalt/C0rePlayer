package com.c0replayer.core.network.http

import com.c0replayer.core.network.TestSupport
import com.google.common.truth.Truth.assertThat
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertThrows
import org.junit.Test

class SafeRedirectPolicyTest {
    private fun redirect(from: String, location: String, code: Int = 302, headers: Map<String, String> = emptyMap()): Pair<Request, Response> {
        val rb = Request.Builder().url(from.toHttpUrl())
        headers.forEach { (k, v) -> rb.header(k, v) }
        val req = rb.build()
        val res = Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("r")
            .header("Location", location).build()
        return req to res
    }

    @Test
    fun `HTTPS auf HTTP wird blockiert`() {
        val (req, res) = redirect("https://a.example/x", "http://a.example/y")
        assertThrows(InsecureRedirectException::class.java) { SafeRedirectPolicy.nextRequest(req, res) }
    }

    @Test
    fun `HTTP auf HTTPS und HTTP auf HTTP bleiben erlaubt`() {
        val (r1, s1) = redirect("http://a.example/x", "https://a.example/y")
        assertThat(SafeRedirectPolicy.nextRequest(r1, s1)?.url.toString()).isEqualTo("https://a.example/y")
        val (r2, s2) = redirect("http://a.example/x", "http://b.example/y")
        assertThat(SafeRedirectPolicy.nextRequest(r2, s2)).isNotNull()
    }

    @Test
    fun `Origin-Wechsel entfernt sensible Header`() {
        val h = mapOf("Authorization" to "Bearer x", "X-Plex-Token" to "t", "X-MediaBrowser-Token" to "m", "Cookie" to "c", "Accept" to "a")
        val (req, res) = redirect("https://a.example/x", "https://b.example/y", headers = h)
        val next = SafeRedirectPolicy.nextRequest(req, res)!!
        assertThat(next.header("Authorization")).isNull()
        assertThat(next.header("X-Plex-Token")).isNull()
        assertThat(next.header("X-MediaBrowser-Token")).isNull()
        assertThat(next.header("Cookie")).isNull()
        assertThat(next.header("Accept")).isEqualTo("a")
    }

    @Test
    fun `Port-Wechsel gilt als anderer Origin`() {
        val (req, res) = redirect("https://a.example/x", "https://a.example:8443/y", headers = mapOf("X-Emby-Token" to "t"))
        assertThat(SafeRedirectPolicy.nextRequest(req, res)!!.header("X-Emby-Token")).isNull()
    }

    @Test
    fun `Same-Origin behaelt Header`() {
        val (req, res) = redirect("https://a.example/x", "/y", headers = mapOf("Authorization" to "Bearer x"))
        assertThat(SafeRedirectPolicy.nextRequest(req, res)!!.header("Authorization")).isEqualTo("Bearer x")
    }

    @Test
    fun `Basis-Client folgt Redirects und begrenzt ihre Anzahl`() {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/b"))
            server.enqueue(MockResponse().setBody("ok"))
            TestSupport.okHttp.newCall(Request.Builder().url(server.url("/a")).build()).execute().use {
                assertThat(it.body?.string()).isEqualTo("ok")
            }
            repeat(SafeRedirectPolicy.MAX_REDIRECTS + 2) {
                server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/loop"))
            }
            assertThrows(InsecureRedirectException::class.java) {
                TestSupport.okHttp.newCall(Request.Builder().url(server.url("/loop")).build()).execute()
            }
        }
    }
}
