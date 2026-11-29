package com.c0replayer.core.player.reconnect

import androidx.media3.common.C
import androidx.media3.common.ParserException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import androidx.media3.exoplayer.upstream.Loader
import java.io.FileNotFoundException

/**
 * Lade-Fehlerstrategie für instabile IPTV-Streams.
 *
 * Bei [HttpDataSource.HttpDataSourceException] im Live-Stream (Timeouts, Verbindungsabbrüche, 5xx) versucht
 * ExoPlayer es mit exponentiellem Backoff erneut, ohne dass ein Fehler an den Player durchgereicht und die
 * Wiedergabe beendet wird. Endgültige HTTP-Antworten (401/403/404/410 – z. B. abgelaufenes Abo, falsche
 * Zugangsdaten, entfernter Sender) werden weder bei Live noch bei VOD wiederholt; für VOD scheitern zudem
 * Parser-Fehler sofort, damit der Benutzer nicht unnötig wartet. Ausweich-Logik der Basisklasse (z. B.
 * Ausschluss einer HLS-Variante) bleibt unberührt.
 */
@UnstableApi
class SmartReconnectLoadErrorPolicy(
    private val isLive: () -> Boolean,
    private val maxLiveRetries: Int = DEFAULT_MAX_LIVE_RETRIES,
    private val backoff: ReconnectBackoff = ReconnectBackoff(jitterFraction = 0.1),
) : DefaultLoadErrorHandlingPolicy() {

    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorInfo): Long {
        val exception = loadErrorInfo.exception
        if (exception is ParserException && !isLive()) return C.TIME_UNSET
        if (exception is FileNotFoundException || exception is Loader.UnexpectedLoaderException) return C.TIME_UNSET

        if (exception is HttpDataSource.InvalidResponseCodeException && exception.responseCode in PERMANENT_HTTP_CODES) {
            return C.TIME_UNSET
        }
        if (exception is HttpDataSource.HttpDataSourceException || isLive()) {
            return backoff.delayFor(loadErrorInfo.errorCount)
        }
        return super.getRetryDelayMsFor(loadErrorInfo)
    }

    override fun getMinimumLoadableRetryCount(dataType: Int): Int =
        if (isLive()) maxLiveRetries else super.getMinimumLoadableRetryCount(dataType)

    companion object {
        const val DEFAULT_MAX_LIVE_RETRIES = 12

        /** HTTP-Statuscodes, bei denen ein erneuter Versuch sinnlos ist (Live und VOD). */
        val PERMANENT_HTTP_CODES: Set<Int> = setOf(401, 403, 404, 410)

        /**
         * Sucht in der Ursachenkette nach einer [HttpDataSource.InvalidResponseCodeException] mit endgültigem
         * Statuscode und liefert diesen, sonst `null`. Wird auch für den Reconnect auf Player-Ebene genutzt.
         */
        fun permanentHttpResponseCode(error: Throwable?): Int? =
            generateSequence(error) { it.cause.takeIf { cause -> cause !== it } }
                .take(MAX_CAUSE_DEPTH)
                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                .firstOrNull { it.responseCode in PERMANENT_HTTP_CODES }
                ?.responseCode

        private const val MAX_CAUSE_DEPTH = 10
    }
}
