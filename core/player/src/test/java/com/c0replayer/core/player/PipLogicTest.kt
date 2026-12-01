package com.c0replayer.core.player

import com.c0replayer.core.player.pip.PipLogic
import com.c0replayer.core.player.pip.PlaybackTarget
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PipLogicTest {
    @Test
    fun eligible_whenPlaying() = assertTrue(PipLogic.eligible(true, true, isPlaying = true, isBuffering = false))

    @Test
    fun eligible_whenBuffering() = assertTrue(PipLogic.eligible(true, true, isPlaying = false, isBuffering = true))

    @Test
    fun notEligible_whenPausedOrHiddenOrNoMedia() {
        assertFalse(PipLogic.eligible(true, true, isPlaying = false, isBuffering = false))
        assertFalse(PipLogic.eligible(false, true, isPlaying = true, isBuffering = false))
        assertFalse(PipLogic.eligible(true, false, isPlaying = true, isBuffering = true))
    }

    @Test
    fun miniPlayer_visibleOnlyWhenPlayerHiddenWithMediaOutsidePip() {
        assertTrue(PipLogic.miniPlayerVisible(playerVisible = false, hasRequest = true, inPictureInPicture = false))
        assertFalse(PipLogic.miniPlayerVisible(playerVisible = true, hasRequest = true, inPictureInPicture = false))
        assertFalse(PipLogic.miniPlayerVisible(playerVisible = false, hasRequest = false, inPictureInPicture = false))
        assertFalse(PipLogic.miniPlayerVisible(playerVisible = false, hasRequest = true, inPictureInPicture = true))
    }

    @Test
    fun adopt_onlyForIdenticalTargetWithRunningMedia() {
        val a = PlaybackTarget(channelId = 5)
        assertTrue(PipLogic.canAdopt(a, PlaybackTarget(channelId = 5), hasRequest = true))
        assertFalse(PipLogic.canAdopt(a, PlaybackTarget(channelId = 6), hasRequest = true))
        assertFalse(PipLogic.canAdopt(a, a, hasRequest = false))
        assertFalse(PipLogic.canAdopt(null, a, hasRequest = true))
    }
}
