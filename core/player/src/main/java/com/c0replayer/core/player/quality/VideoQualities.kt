package com.c0replayer.core.player.quality

import com.c0replayer.core.player.engine.VideoQualityOption
import java.util.Locale

/** Rohdaten einer Videospur (aus Media3 `Tracks`), unabhängig von Android. */
data class VideoTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val width: Int,
    val height: Int,
    val bitrate: Int,
    val isSupported: Boolean,
    val isSelected: Boolean,
)

object VideoQualities {
    /**
     * Nur unterstuetzte Spuren mit bekannter Hoehe, absteigend nach Hoehe (dann Bitrate). Spuren gleicher
     * Hoehe bleiben nur bei unterschiedlicher Bitrate erhalten (bei Gleichstand gewinnt die gewaehlte).
     */
    fun options(tracks: List<VideoTrackInfo>): List<VideoQualityOption> {
        val sorted = tracks
            .filter { it.isSupported && it.height > 0 }
            .sortedWith(compareByDescending<VideoTrackInfo> { it.height }.thenByDescending { it.bitrate })
        val result = mutableListOf<VideoTrackInfo>()
        for (t in sorted) {
            val dupIndex = result.indexOfFirst { it.height == t.height && it.bitrate == t.bitrate }
            if (dupIndex < 0) {
                result += t
            } else if (t.isSelected && !result[dupIndex].isSelected) {
                result[dupIndex] = t
            }
        }
        val heightCount = result.groupingBy { it.height }.eachCount()
        return result.map {
            VideoQualityOption(
                groupIndex = it.groupIndex,
                trackIndex = it.trackIndex,
                width = it.width,
                height = it.height,
                bitrate = it.bitrate,
                label = if ((heightCount[it.height] ?: 0) > 1) label(it.height, it.bitrate) else label(it.height, 0),
                isSelected = it.isSelected,
            )
        }
    }

    /** "1080p", "2160p (4K)"; mit bekannter [bitrate] (bit/s) und `> 0`: "720p · 3.2 Mbit/s" (sprachneutral wie StatsFormat). */
    fun label(height: Int, bitrate: Int): String {
        val base = if (height >= 2160) "${height}p (4K)" else "${height}p"
        if (bitrate <= 0) return base
        val mbit = bitrate / 1_000_000.0
        return "$base · ${String.format(Locale.ROOT, "%.1f", mbit)} Mbit/s"
    }
}
