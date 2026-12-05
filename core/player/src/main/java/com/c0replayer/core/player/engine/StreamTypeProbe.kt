package com.c0replayer.core.player.engine

import com.c0replayer.core.common.dispatchers.C0reDispatchers
import com.c0replayer.core.common.dispatchers.Dispatcher
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.c0replayer.core.model.UserAgents
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Bestimmt den Typ eines HTTP-Streams, dessen URL keinen Hinweis enthält: kurzer GET, Auswertung des
 * `Content-Type` und – falls der nichtssagend ist – der ersten Bytes. Die Verbindung wird sofort wieder
 * geschlossen, damit Anbieter mit Verbindungslimit nicht blockiert werden. Bei Fehler/Zeitüberschreitung
 * `null`: ExoPlayer versucht es dann wie bisher selbst.
 */
@Singleton
class StreamTypeProbe @Inject constructor(
    okHttpClient: OkHttpClient,
    @Dispatcher(C0reDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    private val client = okHttpClient.newBuilder()
        .connectTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .readTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .build()

    suspend fun probe(url: String, userAgent: String?, referrer: String?): String? {
        val scheme = StreamMimeResolver.schemeOf(url)
        if (scheme != "http" && scheme != "https") return null
        return withTimeoutOrNull(PROBE_TIMEOUT_MS * 2) {
            withContext(ioDispatcher) {
                try {
                    val request = Request.Builder().url(url).get()
                        .apply {
                            UserAgents.first(userAgent)?.let { header("User-Agent", it) }
                            referrer?.let { header("Referer", it) }
                        }
                        .build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        StreamMimeResolver.fromContentType(response.header("Content-Type"))
                            ?: StreamMimeResolver.fromExtension(
                                response.request.url.encodedPath.substringAfterLast('/').substringAfterLast('.', ""),
                            )
                            ?: response.body.source().let { source ->
                                source.request(SNIFF_BYTES)
                                StreamMimeResolver.sniff(source.buffer.copy().readByteArray(minOf(SNIFF_BYTES, source.buffer.size)))
                            }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    private companion object {
        const val PROBE_TIMEOUT_MS = 2_500L
        const val SNIFF_BYTES = 64L
    }
}
