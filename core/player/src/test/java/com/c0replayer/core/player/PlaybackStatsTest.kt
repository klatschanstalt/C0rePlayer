package com.c0replayer.core.player

import android.view.Display
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import com.c0replayer.core.player.display.DisplayModeInfo
import com.c0replayer.core.player.display.FrameRateMatcher
import com.c0replayer.core.player.stats.DeviceCapabilitiesProvider
import com.c0replayer.core.player.stats.HdrClassifier
import com.c0replayer.core.player.stats.HdrFormat
import com.c0replayer.core.player.stats.StatsFormat
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlaybackStatsTest {

    @Test
    fun hdrClassifier_detectsDolbyVisionHdr10AndHlg() {
        assertThat(HdrClassifier.classify(MimeTypes.VIDEO_DOLBY_VISION, null, null)).isEqualTo(HdrFormat.DOLBY_VISION)
        assertThat(HdrClassifier.classify(MimeTypes.VIDEO_H265, "dvh1.08.06", C.COLOR_TRANSFER_ST2084)).isEqualTo(HdrFormat.DOLBY_VISION)
        assertThat(HdrClassifier.classify(MimeTypes.VIDEO_H265, "hvc1.2.4.L153", C.COLOR_TRANSFER_ST2084)).isEqualTo(HdrFormat.HDR10)
        assertThat(HdrClassifier.classify(MimeTypes.VIDEO_H265, null, C.COLOR_TRANSFER_HLG)).isEqualTo(HdrFormat.HLG)
        assertThat(HdrClassifier.classify(MimeTypes.VIDEO_H264, "avc1.640028", C.COLOR_TRANSFER_SDR)).isEqualTo(HdrFormat.SDR)
        assertThat(HdrClassifier.classify(null, null, null)).isEqualTo(HdrFormat.SDR)
    }

    @Test
    fun displayHdrTypes_mapToFormats() {
        val types = intArrayOf(
            Display.HdrCapabilities.HDR_TYPE_HDR10,
            Display.HdrCapabilities.HDR_TYPE_HLG,
            Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION,
            Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS,
            999,
        )
        assertThat(DeviceCapabilitiesProvider.hdrFormatsFor(types))
            .containsExactly(HdrFormat.HDR10, HdrFormat.HLG, HdrFormat.DOLBY_VISION, HdrFormat.HDR10_PLUS)
        assertThat(DeviceCapabilitiesProvider.hdrFormatsFor(IntArray(0))).isEmpty()
    }

    @Test
    fun format_valuesAreReadable() {
        assertThat(StatsFormat.codec(MimeTypes.VIDEO_H265)).isEqualTo("H.265")
        assertThat(StatsFormat.codec(MimeTypes.AUDIO_E_AC3_JOC)).isEqualTo("E-AC-3 Atmos")
        assertThat(StatsFormat.codec("video/x-unknown")).isEqualTo("X-UNKNOWN")
        assertThat(StatsFormat.codec(null)).isEqualTo(StatsFormat.UNKNOWN)
        assertThat(StatsFormat.bitrate(4_200_000)).isEqualTo("4.20 Mbit/s")
        assertThat(StatsFormat.bitrate(128_000)).isEqualTo("128 kbit/s")
        assertThat(StatsFormat.bitrate(0)).isEqualTo(StatsFormat.UNKNOWN)
        assertThat(StatsFormat.resolution(1920, 1080, 50f)).isEqualTo("1920×1080 @ 50 fps")
        assertThat(StatsFormat.resolution(3840, 2160, 23.976f)).isEqualTo("3840×2160 @ 23.976 fps")
        assertThat(StatsFormat.resolution(0, 0, 25f)).isEqualTo(StatsFormat.UNKNOWN)
        assertThat(StatsFormat.channels(6)).isEqualTo("5.1")
        assertThat(StatsFormat.sampleRate(44_100)).isEqualTo("44.1 kHz")
        assertThat(StatsFormat.sampleRate(48_000)).isEqualTo("48 kHz")
        assertThat(StatsFormat.seconds(12_345)).isEqualTo("12.3 s")
        assertThat(StatsFormat.hdrList(setOf(HdrFormat.HLG, HdrFormat.HDR10))).isEqualTo("HDR10, HLG")
        assertThat(StatsFormat.hdrList(emptySet())).isEqualTo("SDR")
    }

    private val uhd60 = DisplayModeInfo(1, 3840, 2160, 60f)
    private val tvModes = listOf(
        uhd60,
        DisplayModeInfo(2, 3840, 2160, 50f),
        DisplayModeInfo(3, 3840, 2160, 23.976f),
        DisplayModeInfo(4, 3840, 2160, 24f),
        DisplayModeInfo(5, 3840, 2160, 59.94f),
        DisplayModeInfo(6, 1920, 1080, 25f),
    )

    @Test
    fun frameRateMatcher_prefersExactRateAndKeepsResolution() {
        assertThat(FrameRateMatcher.pick(tvModes, uhd60, 23.976f)).isEqualTo(3)
        assertThat(FrameRateMatcher.pick(tvModes, uhd60, 24f)).isEqualTo(4)
        assertThat(FrameRateMatcher.pick(tvModes, uhd60, 25f)).isEqualTo(2) // 50 Hz; 1080p25 hat andere Auflösung
        assertThat(FrameRateMatcher.pick(tvModes, uhd60, 29.97f)).isEqualTo(5)
    }

    @Test
    fun frameRateMatcher_keepsMatchingModeAndFallsBackToNearRate() {
        assertThat(FrameRateMatcher.pick(tvModes, uhd60, 60f)).isNull()
        assertThat(FrameRateMatcher.pick(tvModes, uhd60, 30f)).isNull() // 60 Hz passt bereits (2×)
        val noFilmMode = listOf(uhd60, DisplayModeInfo(4, 3840, 2160, 24f))
        assertThat(FrameRateMatcher.pick(noFilmMode, uhd60, 23.976f)).isEqualTo(4)
        assertThat(FrameRateMatcher.pick(listOf(uhd60), uhd60, 25f)).isNull()
        assertThat(FrameRateMatcher.pick(tvModes, uhd60, 0f)).isNull()
    }
}
