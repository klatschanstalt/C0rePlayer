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
 * Bei [HttpDataSource.HttpDataSourceException] im Live-Stream (Timeouts, Verbindungsabbrüche, 5xx, aber auch
 * kurzzeitige 403/404 bei Segmenten) versucht ExoPlayer es mit exponentiellem Backoff erneut, ohne dass ein
 * Fehler an den Player durchgereicht und die Wiedergabe beendet wird. Für VOD scheitern endgültige Fehler
 * (404/410, Parser-Fehler) sofort, damit der Benutzer nicht unnötig wartet.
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

        if (exception is HttpDataSource.InvalidResponseCodeException && !isLive()) {
            if (exception.responseCode in PERMANENT_VOD_CODES) return C.TIME_UNSET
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
        private val PERMANENT_VOD_CODES = setOf(401, 403, 404, 410)
    }
}
