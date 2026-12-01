package com.c0replayer.core.player.pip

/** Reine Entscheidungslogik für PiP und Miniplayer (JVM-testbar). */
object PipLogic {
    /**
     * PiP ist erlaubt, wenn der Vollbild-Player sichtbar ist und etwas läuft. Puffern zählt als aktiv
     * (ExoPlayer meldet dann `isPlaying=false`, obwohl `playWhenReady` gesetzt ist).
     */
    fun eligible(playerVisible: Boolean, hasRequest: Boolean, isPlaying: Boolean, isBuffering: Boolean): Boolean =
        playerVisible && hasRequest && (isPlaying || isBuffering)

    /** Miniplayer: Wiedergabe aktiv, Vollbild-Player nicht sichtbar und nicht im PiP-Fenster. */
    fun miniPlayerVisible(playerVisible: Boolean, hasRequest: Boolean, inPictureInPicture: Boolean): Boolean =
        !playerVisible && hasRequest && !inPictureInPicture

    /** Laufenden Stream übernehmen statt neu zu laden: identisches Ziel und weiterhin aktive Wiedergabe. */
    fun canAdopt(active: PlaybackTarget?, requested: PlaybackTarget, hasRequest: Boolean): Boolean =
        hasRequest && active != null && active == requested
}

/** Identifiziert, welcher Inhalt gerade läuft (Navigationsargumente des Players; 0 = nicht gesetzt). */
data class PlaybackTarget(
    val channelId: Long = 0,
    val vodId: Long = 0,
    val episodeId: Long = 0,
    val programId: Long = 0,
    val progressKey: String? = null,
)
