package com.c0replayer.feature.playerui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.c0replayer.core.designsystem.glass.glassHighlight
import com.c0replayer.core.designsystem.theme.OnVideoColors
import com.c0replayer.core.designsystem.theme.tabularNumbers
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.player.stats.PlaybackStats
import com.c0replayer.core.player.stats.StatsFormat
import com.c0replayer.feature.playerui.R

/** Eine Zeile des Statistik-Overlays: Beschriftung (lokalisiert) und Wert (technisch, sprachneutral). */
data class StatsRow(val labelRes: Int, val value: String)

/** Baut die Zeilen des Overlays; reine Funktion (JVM-testbar). */
fun statsRows(stats: PlaybackStats): List<StatsRow> = buildList {
    val videoCodec = StatsFormat.codec(stats.videoMime)
    add(StatsRow(R.string.playerui_stats_video, "$videoCodec · ${StatsFormat.resolution(stats.width, stats.height, stats.frameRate)}"))
    add(StatsRow(R.string.playerui_stats_video_bitrate, StatsFormat.bitrate(stats.videoBitrate.toLong())))
    add(StatsRow(R.string.playerui_stats_hdr, stats.videoHdr.label))
    add(StatsRow(R.string.playerui_stats_video_decoder, stats.videoDecoder ?: StatsFormat.UNKNOWN))
    add(
        StatsRow(
            R.string.playerui_stats_audio,
            listOf(StatsFormat.codec(stats.audioMime), StatsFormat.channels(stats.audioChannels), StatsFormat.sampleRate(stats.audioSampleRate))
                .joinToString(" · "),
        ),
    )
    add(StatsRow(R.string.playerui_stats_audio_decoder, stats.audioDecoder ?: StatsFormat.UNKNOWN))
    add(StatsRow(R.string.playerui_stats_buffer, StatsFormat.seconds(stats.bufferedMs)))
    add(StatsRow(R.string.playerui_stats_bandwidth, StatsFormat.bitrate(stats.bandwidthBps)))
    add(StatsRow(R.string.playerui_stats_dropped, stats.droppedFrames.toString()))
    val dv = if (stats.dolbyVisionDecoder) " · DV-Decoder" else ""
    add(StatsRow(R.string.playerui_stats_display, StatsFormat.hdrList(stats.displayHdr) + dv))
}

/** Technisches Overlay („Statistik für Experten“); liegt auf Video, daher themenunabhängig hell auf dunkel. */
@Composable
fun StatsPanel(stats: PlaybackStats, modifier: Modifier = Modifier) {
    Column(
        modifier
            .widthIn(max = 420.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(OnVideoColors.ScrimStrong, RoundedCornerShape(16.dp))
            .glassHighlight(shape = RoundedCornerShape(16.dp))
            .padding(horizontal = C0reTheme.spacing.m, vertical = C0reTheme.spacing.s),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(stringResource(R.string.playerui_stats_title), color = OnVideoColors.Content, style = MaterialTheme.typography.labelLarge)
        statsRows(stats).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                Text(
                    stringResource(row.labelRes),
                    color = OnVideoColors.ContentSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.widthIn(min = 96.dp),
                )
                Text(row.value, color = OnVideoColors.Content, style = MaterialTheme.typography.labelSmall.tabularNumbers().copy(fontFamily = FontFamily.Monospace))
            }
        }
    }
}
