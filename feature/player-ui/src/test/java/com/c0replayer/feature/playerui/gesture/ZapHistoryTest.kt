package com.c0replayer.feature.playerui.gesture

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ZapHistoryTest {

    @Test
    fun noPrevious_beforeSecondChannel() {
        val history = ZapHistory()
        assertThat(history.recall()).isNull()
        history.onPlayed(1)
        assertThat(history.previousId).isNull()
        assertThat(history.recall()).isNull()
    }

    @Test
    fun remembersPreviousChannel() {
        val history = ZapHistory()
        history.onPlayed(1)
        history.onPlayed(2)
        history.onPlayed(3)
        assertThat(history.previousId).isEqualTo(2)
    }

    @Test
    fun samePlayedChannelTwice_keepsPrevious() {
        val history = ZapHistory()
        history.onPlayed(1)
        history.onPlayed(2)
        history.onPlayed(2)
        assertThat(history.previousId).isEqualTo(1)
    }

    @Test
    fun recall_togglesBetweenTwoChannels() {
        val history = ZapHistory()
        history.onPlayed(1)
        history.onPlayed(2)
        assertThat(history.recall()).isEqualTo(1)
        history.onPlayed(1) // Wiedergabe meldet den Zielsender; darf nichts ändern
        assertThat(history.previousId).isEqualTo(2)
        assertThat(history.recall()).isEqualTo(2)
        assertThat(history.previousId).isEqualTo(1)
    }
}
