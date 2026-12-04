package com.c0replayer.core.player

import com.c0replayer.core.player.text.SubtitleOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleOffsetTest {
    @Test
    fun positiveDelayShowsSubtitlesLater() {
        // 500 ms später: bei Wiedergabeposition 10 s sieht der Text-Renderer 9,5 s.
        assertEquals(9_500_000L, SubtitleOffset.shiftedPositionUs(10_000_000L, 500_000L))
    }

    @Test
    fun negativeDelayShowsSubtitlesEarlier() {
        assertEquals(10_500_000L, SubtitleOffset.shiftedPositionUs(10_000_000L, -500_000L))
    }

    @Test
    fun positionNeverNegative() {
        assertEquals(0L, SubtitleOffset.shiftedPositionUs(200_000L, 1_000_000L))
    }

    @Test
    fun delayIsClampedAndConvertedToMicros() {
        val o = SubtitleOffset()
        o.delayMs = 50_000
        assertEquals(SubtitleOffset.MAX_DELAY_MS, o.delayMs)
        o.delayMs = -250
        assertEquals(-250L, o.delayMs)
    }
}
