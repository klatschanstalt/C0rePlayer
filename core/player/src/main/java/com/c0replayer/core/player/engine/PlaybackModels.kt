package com.c0replayer.core.player.engine

import com.c0replayer.core.model.ProgressType

/** Alles, was zum Starten einer Wiedergabe nötig ist – unabhängig von der Quelle. */
data class PlaybackRequest(
    val url: String,
    val title: String,
    val subtitle: String? = null,
    val artworkUrl: String? = null,
    val isLive: Boolean,
    val contentKey: String? = null,
    val progressType: ProgressType? = null,
    val itemId: Long = 0,
    val startPositionMs: Long = 0,
    val userAgent: String? = null,
    val referrer: String? = null,
    val mimeType: String? = null,
    val externalSubtitles: List<ExternalSubtitle> = emptyList(),
)

data class ExternalSubtitle(val uri: String, val mimeType: String, val language: String?, val label: String?)

enum class TrackKind { AUDIO, TEXT, VIDEO }

data class TrackOption(
    val kind: TrackKind,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?,
    val isSelected: Boolean,
    val isSupported: Boolean,
)

data class PlayerUiState(
    val request: PlaybackRequest? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedPositionMs: Long = 0,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val reconnectAttempt: Int = 0,
    val errorMessage: String? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val textTracks: List<TrackOption> = emptyList(),
    val subtitlesEnabled: Boolean = false,
    val audioDelayMs: Int = 0,
    val isCasting: Boolean = false,
) {
    val isLive: Boolean get() = request?.isLive == true
    val isReconnecting: Boolean get() = reconnectAttempt > 0
}
