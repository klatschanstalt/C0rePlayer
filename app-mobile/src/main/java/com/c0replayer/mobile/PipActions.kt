package com.c0replayer.mobile

/** Steuerelemente im PiP-Fenster. */
enum class PipAction { REWIND, PLAY_PAUSE, FORWARD }

object PipActions {
    const val SEEK_STEP_MS = 10_000L

    /** Live: nur Play/Pause. VOD: 10 s zurück, Play/Pause, 10 s vor. */
    fun forState(isPlaying: Boolean, isLive: Boolean): List<PipAction> =
        if (isLive) listOf(PipAction.PLAY_PAUSE)
        else listOf(PipAction.REWIND, PipAction.PLAY_PAUSE, PipAction.FORWARD)
}
