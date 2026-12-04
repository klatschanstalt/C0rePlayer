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
    /** Ausweich-Streams desselben Live-Senders (gleiche `tvg-id`), in Reihenfolge; werden erst bei Bedarf aufgelöst. */
    val alternatives: List<StreamAlternative> = emptyList(),
    /**
     * Credential-freie Platzhalter-URL (`c0re://source/...`) des Inhalts. Nur sie darf in Fortschritt/Download-Index
     * gespeichert werden; [url] enthält ggf. Zugangsdaten und lebt nur zur Laufzeit (Audit CP-01).
     */
    val persistedUrl: String? = null,
    /** Intern: bei vollständig heruntergeladenen Inhalten die Platzhalter-URI, unter der der Cache-Eintrag liegt. */
    val offlineUri: String? = null,
    /** Intern: zur Laufzeit aufgelöste Cover-URL (Platzhalter → echte URL) für MediaSession/Benachrichtigung. */
    val resolvedArtworkUrl: String? = null,
)

/** Noch nicht aufgelöster Ausweich-Stream; Auflösung über `ContentResolver.resolvePlayback(sourceId, url)`. */
data class StreamAlternative(val sourceId: Long, val url: String, val label: String? = null)

/** Stand des Stream-Failovers: [index] von [total] Alternativen ist aktiv; [inProgress] bis der Stream läuft. */
data class FailoverStatus(val index: Int, val total: Int, val inProgress: Boolean)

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

/** Auswählbare Videoqualität (Auflösungsstufe) des laufenden Streams. */
data class VideoQualityOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val width: Int,
    val height: Int,
    val bitrate: Int,
    val label: String,
    val isSelected: Boolean,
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
    /** Bildrate des aktuellen Videos (0 = unbekannt), Grundlage der Bildwiederholraten-Anpassung. */
    val videoFrameRate: Float = 0f,
    val reconnectAttempt: Int = 0,
    val errorMessage: String? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val textTracks: List<TrackOption> = emptyList(),
    val subtitlesEnabled: Boolean = false,
    val audioDelayMs: Int = 0,
    /** Untertitel-Versatz der Sitzung in ms (positiv = später). */
    val subtitleDelayMs: Long = 0,
    val nightMode: Boolean = false,
    val isCasting: Boolean = false,
    val failover: FailoverStatus? = null,
    val videoQualities: List<VideoQualityOption> = emptyList(),
    /** `true`, solange keine feste Videoqualität gewählt ist (adaptiv). */
    val qualityAuto: Boolean = true,
    val playbackSpeed: Float = 1f,
    /** Absoluter Ablaufzeitpunkt (Clock-ms) des Sleep-Timers, `null` = kein Zeit-Timer. */
    val sleepTimerEndsAtMs: Long? = null,
    /** Pausieren am Ende der Folge/des Films. */
    val sleepAtEndOfItem: Boolean = false,
) {
    val isLive: Boolean get() = request?.isLive == true
    val isReconnecting: Boolean get() = reconnectAttempt > 0
}
