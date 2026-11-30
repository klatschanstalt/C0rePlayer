package com.c0replayer.core.player

import androidx.media3.common.PlaybackException
import com.c0replayer.core.player.reconnect.RecoveryAction
import com.c0replayer.core.player.reconnect.RecoveryPolicy
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RecoveryPolicyTest {

    private fun decide(
        code: Int,
        isLive: Boolean,
        attempt: Int = 1,
        permanent: Boolean = false,
        alternative: Boolean = false,
        smart: Boolean = true,
    ) = RecoveryPolicy.decide(
        errorCode = code, permanentHttpFailure = permanent, isLive = isLive, attempt = attempt,
        maxAttempts = 3, smartReconnect = smart, hasAlternative = alternative,
    )

    @Test
    fun live_networkErrors_reconnectAtLiveEdge() {
        assertThat(decide(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, isLive = true))
            .isEqualTo(RecoveryAction.RECONNECT_LIVE_EDGE)
        assertThat(decide(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, isLive = true))
            .isEqualTo(RecoveryAction.RECONNECT_LIVE_EDGE)
        assertThat(decide(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW, isLive = true))
            .isEqualTo(RecoveryAction.RECONNECT_LIVE_EDGE)
    }

    @Test
    fun vod_networkErrors_resumeAtPosition() {
        assertThat(decide(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, isLive = false))
            .isEqualTo(RecoveryAction.RECONNECT_RESUME)
        assertThat(decide(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, isLive = false))
            .isEqualTo(RecoveryAction.RECONNECT_RESUME) // 5xx; endgültige Codes kommen über permanentHttpFailure
    }

    @Test
    fun vod_doesNotRetryBrokenFilesOrPermanentErrors() {
        assertThat(decide(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, isLive = false))
            .isEqualTo(RecoveryAction.GIVE_UP)
        assertThat(decide(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, isLive = false))
            .isEqualTo(RecoveryAction.GIVE_UP)
        assertThat(decide(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, isLive = false, permanent = true, alternative = true))
            .isEqualTo(RecoveryAction.GIVE_UP)
    }

    @Test
    fun live_permanentAndDecoderErrors_failOverWhenPossible() {
        assertThat(decide(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, isLive = true, permanent = true, alternative = true))
            .isEqualTo(RecoveryAction.FAILOVER)
        assertThat(decide(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, isLive = true, permanent = true))
            .isEqualTo(RecoveryAction.GIVE_UP)
        assertThat(decide(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, isLive = true, alternative = true))
            .isEqualTo(RecoveryAction.FAILOVER)
    }

    @Test
    fun exhaustedAttempts_failOverOnLiveOnly() {
        assertThat(decide(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, isLive = true, attempt = 4, alternative = true))
            .isEqualTo(RecoveryAction.FAILOVER)
        assertThat(decide(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, isLive = true, attempt = 4))
            .isEqualTo(RecoveryAction.GIVE_UP)
        assertThat(decide(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, isLive = false, attempt = 4, alternative = true))
            .isEqualTo(RecoveryAction.GIVE_UP)
    }

    @Test
    fun smartReconnectDisabled_alwaysGivesUp() {
        assertThat(decide(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, isLive = true, smart = false, alternative = true))
            .isEqualTo(RecoveryAction.GIVE_UP)
    }
}
