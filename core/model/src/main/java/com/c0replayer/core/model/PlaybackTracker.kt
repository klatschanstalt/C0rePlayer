package com.c0replayer.core.model

enum class PlaybackAction { START, PAUSE, STOP }

/** Wiedergabe-Ereignis eines VOD-Inhalts (Film/Episode) für externe Dienste wie Trakt. */
data class PlaybackEvent(
    val type: ProgressType,
    val itemId: Long,
    val action: PlaybackAction,
    val progressPercent: Double,
)

/**
 * Wird vom Player bei Start/Pause/Stop aufgerufen. Implementierungen (z. B. Trakt-Scrobbling in `:core:data`)
 * müssen fehlertolerant sein und dürfen die Wiedergabe nie blockieren.
 */
interface PlaybackTracker {
    suspend fun onPlaybackEvent(event: PlaybackEvent)
}
