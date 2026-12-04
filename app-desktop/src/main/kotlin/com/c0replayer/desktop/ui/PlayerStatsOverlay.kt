package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.mpv.RenderMode
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Rohwerte der mpv-Eigenschaften für das Info-Overlay (alle optional, da nicht jede Quelle alles liefert). */
internal data class PlayerStats(
    val codec: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val fps: Double? = null,
    val videoBitrateBps: Double? = null,
    val audioBitrateBps: Double? = null,
    val hwdec: String? = null,
    val bufferSec: Double? = null,
    val droppedDecoder: Long? = null,
    val droppedOutput: Long? = null,
)

internal object PlayerStatsFormat {
    fun resolution(w: Int?, h: Int?): String? = if (w != null && h != null && w > 0 && h > 0) "${w}x$h" else null

    fun fps(value: Double?): String? = value?.takeIf { it > 0 }?.let { String.format(Locale.ROOT, "%.2f fps", it) }

    fun bitrate(bps: Double?): String? = bps?.takeIf { it > 0 }?.let {
        if (it >= MEGA) String.format(Locale.ROOT, "%.1f Mbit/s", it / MEGA) else String.format(Locale.ROOT, "%.0f kbit/s", it / KILO)
    }

    fun buffer(sec: Double?): String? = sec?.takeIf { it >= 0 }?.let { String.format(Locale.ROOT, "%.1f s", it) }

    fun drops(decoder: Long?, output: Long?): String? =
        if (decoder == null && output == null) null else "${decoder ?: 0} / ${output ?: 0}"

    /** Kommt `hwdec-current` als "no"/leer, läuft die Software-Dekodierung. */
    fun hwdec(value: String?): String? = value?.takeIf { it.isNotBlank() }?.let { if (it == "no") "software" else it }

    private const val KILO = 1000.0
    private const val MEGA = 1_000_000.0
}

private const val STATS_INTERVAL_MS = 1_000L

private fun MpvPlayer.stats(): PlayerStats = PlayerStats(
    codec = getProperty("video-codec")?.takeIf { it.isNotBlank() } ?: getProperty("video-format"),
    width = getProperty("video-params/w")?.toIntOrNull(),
    height = getProperty("video-params/h")?.toIntOrNull(),
    fps = (getProperty("estimated-vf-fps") ?: getProperty("container-fps"))?.toDoubleOrNull(),
    videoBitrateBps = getProperty("video-bitrate")?.toDoubleOrNull(),
    audioBitrateBps = getProperty("audio-bitrate")?.toDoubleOrNull(),
    hwdec = getProperty("hwdec-current"),
    bufferSec = getProperty("demuxer-cache-duration")?.toDoubleOrNull(),
    droppedDecoder = getProperty("decoder-frame-drop-count")?.toLongOrNull(),
    droppedOutput = getProperty("frame-drop-count")?.toLongOrNull(),
)

/** Info-Overlay (Taste I): Werte werden jede Sekunde auf einem IO-Thread gelesen, nie auf dem UI-Thread. */
@Composable
fun PlayerStatsOverlay(player: MpvPlayer, mode: RenderMode, texts: Texts, modifier: Modifier = Modifier) {
    var stats by remember(player) { mutableStateOf(PlayerStats()) }
    LaunchedEffect(player) {
        while (true) {
            stats = withContext(Dispatchers.IO) { player.stats() }
            delay(STATS_INTERVAL_MS)
        }
    }
    val rows = listOf(
        texts.statsCodec to stats.codec,
        texts.statsResolution to PlayerStatsFormat.resolution(stats.width, stats.height),
        texts.statsFps to PlayerStatsFormat.fps(stats.fps),
        texts.statsBitrate to listOfNotNull(PlayerStatsFormat.bitrate(stats.videoBitrateBps), PlayerStatsFormat.bitrate(stats.audioBitrateBps))
            .joinToString(" + ").ifEmpty { null },
        texts.statsHwdec to PlayerStatsFormat.hwdec(stats.hwdec),
        texts.statsBuffer to PlayerStatsFormat.buffer(stats.bufferSec),
        texts.statsDrops to PlayerStatsFormat.drops(stats.droppedDecoder, stats.droppedOutput),
        texts.statsRender to mode.name,
    )
    GlassSurface(state = null, modifier = modifier.padding(C0reTheme.spacing.l), shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(C0reTheme.spacing.m), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(texts.statsTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            rows.forEach { (label, value) ->
                Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value ?: "–", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
