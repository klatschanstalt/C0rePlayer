package com.c0replayer.core.network

import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.network.di.HttpClientFactory
import com.c0replayer.core.network.json.C0reNetworkJson
import com.google.common.truth.Truth.assertThat
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest

/** Gemeinsame Bausteine für MockWebServer-Tests. */
object TestSupport {
    val json = C0reNetworkJson.default
    val io = Dispatchers.IO
    val okHttp = HttpClientFactory.create(debug = false)

    fun jsonResponse(body: String, code: Int = 200): MockResponse =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    fun MockWebServer.baseUrl(): String = url("/").toString()

    fun MockWebServer.takeRequestOrFail(): RecordedRequest =
        requireNotNull(takeRequest(5, TimeUnit.SECONDS)) { "Kein Request empfangen" }

    fun <T> AppResult<T>.requireSuccess(): T {
        if (this is AppResult.Error) throw AssertionError("Erwartet Success, erhalten: $error")
        return (this as AppResult.Success).data
    }

    fun <T> AppResult<T>.requireError(): AppError {
        assertThat(this).isInstanceOf(AppResult.Error::class.java)
        return (this as AppResult.Error).error
    }
}
