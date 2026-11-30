package com.c0replayer.feature.playerui

import androidx.media3.common.MimeTypes
import com.c0replayer.core.player.stats.HdrFormat
import com.c0replayer.core.player.stats.PlaybackStats
import com.c0replayer.feature.playerui.components.statsRows
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StatsRowsTest {

    @Test
    fun rows_containAllMeasurementsInOrder() {
        val stats = PlaybackStats(
            videoMime = MimeTypes.VIDEO_H265, width = 3840, height = 2160, frameRate = 50f, videoBitrate = 15_000_000,
            videoHdr = HdrFormat.HLG, videoDecoder = "c2.example.hevc.decoder",
            audioMime = MimeTypes.AUDIO_E_AC3, audioChannels = 6, audioSampleRate = 48_000,
            droppedFrames = 3, bufferedMs = 8_000, bandwidthBps = 42_000_000,
            displayHdr = setOf(HdrFormat.HDR10, HdrFormat.HLG), dolbyVisionDecoder = true,
        )
        val rows = statsRows(stats)
        assertThat(rows.map { it.labelRes }).containsExactly(
            R.string.playerui_stats_video, R.string.playerui_stats_video_bitrate, R.string.playerui_stats_hdr,
            R.string.playerui_stats_video_decoder, R.string.playerui_stats_audio, R.string.playerui_stats_audio_decoder,
            R.string.playerui_stats_buffer, R.string.playerui_stats_bandwidth, R.string.playerui_stats_dropped,
            R.string.playerui_stats_display,
        ).inOrder()
        assertThat(rows.map { it.value }).containsExactly(
            "H.265 · 3840×2160 @ 50 fps", "15.00 Mbit/s", "HLG", "c2.example.hevc.decoder",
            "E-AC-3 · 5.1 · 48 kHz", "–", "8.0 s", "42.00 Mbit/s", "3", "HDR10, HLG · DV-Decoder",
        ).inOrder()
    }

    @Test
    fun emptyStats_showPlaceholders() {
        val values = statsRows(PlaybackStats()).map { it.value }
        assertThat(values.first()).isEqualTo("– · –")
        assertThat(values.last()).isEqualTo("SDR")
    }
}
