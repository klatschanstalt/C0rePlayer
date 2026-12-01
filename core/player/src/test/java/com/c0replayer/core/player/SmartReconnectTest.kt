package com.c0replayer.core.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.ParserException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import com.c0replayer.core.player.reconnect.ReconnectBackoff
import com.c0replayer.core.player.reconnect.SmartReconnectLoadErrorPolicy
import com.google.common.truth.Truth.assertThat
import java.io.IOException
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SmartReconnectTest {
    private val dataSpec = DataSpec(Uri.parse("https://stream.example.invalid/live.m3u8"))

    private fun info(exception: IOException, errorCount: Int) = LoadErrorInfo(
        LoadEventInfo.Builder(LoadEventInfo.getNewId(), dataSpec, 0L).build(),
        MediaLoadData(C.DATA_TYPE_MEDIA),
        exception,
        errorCount,
    )

    private fun httpError() = HttpDataSource.HttpDataSourceException(
        IOException("reset"), dataSpec, androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        HttpDataSource.HttpDataSourceException.TYPE_READ,
    )

    private fun responseCode(code: Int) = HttpDataSource.InvalidResponseCodeException(code, null, null, emptyMap(), dataSpec, ByteArray(0))

    @Test
    fun backoff_growsExponentiallyAndCaps() {
        val backoff = ReconnectBackoff()
        assertThat((1..7).map { backoff.delayFor(it) }).containsExactly(500L, 1000L, 2000L, 4000L, 8000L, 16000L, 16000L).inOrder()
        val jittered = ReconnectBackoff(jitterFraction = 0.5).delayFor(2) { 1.0 }
        assertThat(jittered).isEqualTo(1500L)
    }

    @Test
    fun live_retriesHttpErrorsWithBackoff() {
        val policy = SmartReconnectLoadErrorPolicy(isLive = { true }, maxLiveRetries = 20, backoff = ReconnectBackoff())
        assertThat(policy.getRetryDelayMsFor(info(httpError(), 1))).isEqualTo(500L)
        assertThat(policy.getRetryDelayMsFor(info(httpError(), 4))).isEqualTo(4000L)
        // 5xx ist bei Live meist vorübergehend → weiter versuchen
        assertThat(policy.getRetryDelayMsFor(info(responseCode(503), 2))).isEqualTo(1000L)
        assertThat(policy.getMinimumLoadableRetryCount(C.DATA_TYPE_MEDIA)).isEqualTo(20)
    }

    @Test
    fun vod_failsFastOnPermanentErrors() {
        val policy = SmartReconnectLoadErrorPolicy(isLive = { false }, backoff = ReconnectBackoff())
        assertThat(policy.getRetryDelayMsFor(info(responseCode(404), 1))).isEqualTo(C.TIME_UNSET)
        assertThat(policy.getRetryDelayMsFor(info(ParserException.createForMalformedContainer("x", null), 1))).isEqualTo(C.TIME_UNSET)
        assertThat(policy.getRetryDelayMsFor(info(responseCode(503), 2))).isEqualTo(1000L)
        assertThat(policy.getRetryDelayMsFor(info(httpError(), 3))).isEqualTo(2000L)
    }

    @Test
    fun live_doesNotRetryPermanentHttpErrors() {
        val policy = SmartReconnectLoadErrorPolicy(isLive = { true }, maxLiveRetries = 20, backoff = ReconnectBackoff())
        listOf(401, 403, 404, 410).forEach { code ->
            assertThat(policy.getRetryDelayMsFor(info(responseCode(code), 1))).isEqualTo(C.TIME_UNSET)
        }
    }

    @Test
    fun permanentHttpResponseCode_findsCodeInCauseChain() {
        val wrapped = androidx.media3.common.PlaybackException(
            "source", responseCode(403), androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        )
        assertThat(SmartReconnectLoadErrorPolicy.permanentHttpResponseCode(wrapped)).isEqualTo(403)
        assertThat(SmartReconnectLoadErrorPolicy.permanentHttpResponseCode(IOException("x", responseCode(410)))).isEqualTo(410)
        assertThat(SmartReconnectLoadErrorPolicy.permanentHttpResponseCode(responseCode(503))).isNull()
        assertThat(SmartReconnectLoadErrorPolicy.permanentHttpResponseCode(httpError())).isNull()
        assertThat(SmartReconnectLoadErrorPolicy.permanentHttpResponseCode(null)).isNull()
    }
}
