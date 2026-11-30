@file:OptIn(ExperimentalSerializationApi::class)

package com.c0replayer.core.network.http

import java.io.IOException
import java.io.InputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromStream
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/**
 * Dünne, gemeinsame HTTP-Schicht für Clients mit dynamischer Basis-URL (Xtream, Plex, Jellyfin/Emby, Stremio).
 * JSON wird direkt aus dem Body-Stream dekodiert, ohne Zwischen-String.
 */
internal class HttpEngine(
    client: OkHttpClient,
    val json: Json,
) {
    /** API-Client mit callTimeout und Downgrade-Schutz; der Basis-Client bleibt für Streams unverändert. */
    private val client: OkHttpClient = ApiHttpClient.derive(client)


    suspend fun <T> getJson(
        url: HttpUrl,
        deserializer: DeserializationStrategy<T>,
        headers: Headers = NO_HEADERS,
    ): T = readJson(Request.Builder().url(url).headers(headers).get().build(), deserializer)

    suspend fun <T> postJson(
        url: HttpUrl,
        body: JsonElement,
        deserializer: DeserializationStrategy<T>,
        headers: Headers = NO_HEADERS,
    ): T {
        val requestBody = json.encodeToString(JsonElement.serializer(), body).toRequestBody(JSON_MEDIA_TYPE)
        return readJson(Request.Builder().url(url).headers(headers).post(requestBody).build(), deserializer)
    }

    suspend fun <T> readJson(request: Request, deserializer: DeserializationStrategy<T>): T =
        stream(request) { input -> json.decodeFromStream(deserializer, input) }

    /** Öffnet den Antwort-Stream, reicht ihn an [block] weiter und schließt ihn anschließend zuverlässig. */
    suspend fun <R> stream(request: Request, block: suspend (InputStream) -> R): R =
        executeChecked(request).use { response ->
            val body = response.body ?: throw IOException("Leere Antwort")
            body.byteStream().use { block(it) }
        }

    /** Führt den Request aus; Nicht-2xx-Antworten werden geschlossen und als [HttpStatusException] geworfen. */
    suspend fun executeChecked(request: Request): Response {
        val response = client.newCall(request).await()
        if (!response.isSuccessful) {
            val code = response.code
            response.close()
            throw HttpStatusException(code)
        }
        return response
    }

    companion object {
        val NO_HEADERS: Headers = Headers.headersOf()
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

/** Suspendierende Ausführung eines OkHttp-[Call]; bei Coroutine-Abbruch wird auch der Call abgebrochen. */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { runCatching { cancel() } }
    enqueue(
        object : Callback {
            override fun onResponse(call: Call, response: Response) {
                continuation.resume(response) { _ -> response.close() }
            }

            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }
        },
    )
}
