package com.c0replayer.core.player

import com.c0replayer.core.player.quality.PlaybackSpeed
import com.c0replayer.core.player.quality.VideoQualities
import com.c0replayer.core.player.quality.VideoTrackInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoQualitiesTest {
    private fun t(i: Int, h: Int, br: Int = 0, supported: Boolean = true, selected: Boolean = false) =
        VideoTrackInfo(0, i, h * 16 / 9, h, br, supported, selected)

    @Test
    fun sortsDescendingAndDropsUnsupported() {
        val out = VideoQualities.options(listOf(t(0, 480), t(1, 1080), t(2, 720, supported = false), t(3, 720)))
        assertEquals(listOf(1080, 720, 480), out.map { it.height })
        assertEquals(listOf("1080p", "720p", "480p"), out.map { it.label })
    }

    @Test
    fun duplicatesSameHeightAndBitrateAreMerged() {
        val out = VideoQualities.options(listOf(t(0, 720, 3_000_000), t(1, 720, 3_000_000, selected = true)))
        assertEquals(1, out.size)
        assertTrue(out[0].isSelected)
    }

    @Test
    fun sameHeightDifferentBitrateKeptWithBitrateLabel() {
        val out = VideoQualities.options(listOf(t(0, 720, 3_200_000), t(1, 720, 1_500_000)))
        assertEquals(listOf("720p · 3.2 Mbit/s", "720p · 1.5 Mbit/s"), out.map { it.label })
    }

    @Test
    fun label4kAndUnknownHeightSkipped() {
        assertEquals("2160p (4K)", VideoQualities.label(2160, 0))
        assertTrue(VideoQualities.options(listOf(t(0, 0))).isEmpty())
    }

    @Test
    fun speedClamping() {
        assertEquals(0.25f, PlaybackSpeed.clamp(0.1f, false))
        assertEquals(3f, PlaybackSpeed.clamp(5f, false))
        assertEquals(1.5f, PlaybackSpeed.clamp(1.5f, false))
        assertEquals(1f, PlaybackSpeed.clamp(2f, true))
        assertEquals(1f, PlaybackSpeed.clamp(Float.NaN, false))
    }
}
