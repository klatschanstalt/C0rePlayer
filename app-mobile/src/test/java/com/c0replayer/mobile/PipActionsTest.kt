package com.c0replayer.mobile

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PipActionsTest {
    @Test
    fun liveShowsOnlyPlayPause() {
        assertThat(PipActions.forState(isPlaying = true, isLive = true)).containsExactly(PipAction.PLAY_PAUSE)
        assertThat(PipActions.forState(isPlaying = false, isLive = true)).containsExactly(PipAction.PLAY_PAUSE)
    }

    @Test
    fun vodShowsSeekAndPlayPause() {
        assertThat(PipActions.forState(isPlaying = true, isLive = false))
            .containsExactly(PipAction.REWIND, PipAction.PLAY_PAUSE, PipAction.FORWARD).inOrder()
    }
}
