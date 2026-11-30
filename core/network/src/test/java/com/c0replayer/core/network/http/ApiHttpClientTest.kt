package com.c0replayer.core.network.http

import com.c0replayer.core.network.TestSupport
import com.google.common.truth.Truth.assertThat
import java.util.concurrent.TimeUnit
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Test

class ApiHttpClientTest {
    @Test
    fun `abgeleiteter Client hat callTimeout, Basis-Client nicht`() {
        val derived = ApiHttpClient.derive(TestSupport.okHttp)
        assertThat(derived.callTimeoutMillis).isEqualTo(TimeUnit.SECONDS.toMillis(ApiHttpClient.CALL_TIMEOUT_SECONDS).toInt())
        assertThat(TestSupport.okHttp.callTimeoutMillis).isEqualTo(0)
    }

    @Test
    fun `HTTP-Redirect von HTTP auf HTTP bleibt erlaubt`() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/b"))
            server.enqueue(MockResponse().setBody("ok"))
            server.start()
            val client = ApiHttpClient.derive(TestSupport.okHttp)
            client.newCall(Request.Builder().url(server.url("/a")).build()).execute().use {
                assertThat(it.body?.string()).isEqualTo("ok")
            }
        }
    }
}
