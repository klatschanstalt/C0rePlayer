package com.c0replayer.core.player.reconnect

import androidx.media3.common.PlaybackException

/** Reaktion der Engine auf einen Wiedergabefehler, nachdem die Load-Error-Policy aufgegeben hat. */
enum class RecoveryAction {
    /** Live: neu vorbereiten und an den Live-Rand springen. */
    RECONNECT_LIVE_EDGE,

    /** VOD/Catch-up: neu vorbereiten und an der letzten Position weitermachen. */
    RECONNECT_RESUME,

    /** Live: auf den nächsten alternativen Stream desselben Senders (gleiche `tvg-id`) wechseln. */
    FAILOVER,

    /** Fehler anzeigen. */
    GIVE_UP,
}

/**
 * Entscheidet, wie auf einen [PlaybackException]-Fehlercode reagiert wird.
 *
 * - `BEHIND_LIVE_WINDOW` → immer zurück zum Live-Rand (solange Versuche übrig sind).
 * - Netzwerk-/IO-Fehler → erneut verbinden: Live am Live-Rand, VOD an der letzten Position.
 * - Defekter Container/Manifest → nur bei Live erneut versuchen (dort meist ein abgerissenes Segment).
 * - Endgültige HTTP-Fehler (401/403/404/410), Decoder- und Formatfehler → bei Live auf einen alternativen
 *   Stream wechseln, sonst aufgeben.
 * - Sind die Versuche aufgebraucht, wechselt Live ebenfalls auf eine Alternative.
 */
object RecoveryPolicy {

    fun decide(
        errorCode: Int,
        permanentHttpFailure: Boolean,
        isLive: Boolean,
        attempt: Int,
        maxAttempts: Int,
        smartReconnect: Boolean,
        hasAlternative: Boolean,
    ): RecoveryAction {
        if (!smartReconnect) return RecoveryAction.GIVE_UP
        val failoverOrGiveUp = if (isLive && hasAlternative) RecoveryAction.FAILOVER else RecoveryAction.GIVE_UP
        if (permanentHttpFailure) return failoverOrGiveUp

        val transient = when {
            errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> true
            isNetworkError(errorCode) -> true
            errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> isLive
            else -> false
        }
        if (!transient) return failoverOrGiveUp
        if (attempt > maxAttempts) return failoverOrGiveUp
        return if (isLive || errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
            RecoveryAction.RECONNECT_LIVE_EDGE
        } else {
            RecoveryAction.RECONNECT_RESUME
        }
    }

    /**
     * IO-Fehler, die typischerweise vorübergehend sind. `BAD_HTTP_STATUS` zählt dazu (5xx); endgültige
     * Statuscodes werden vorher über `permanentHttpFailure` aussortiert. Fehlende Dateien, Rechte- und
     * Klartext-Verbote sind dauerhaft.
     */
    fun isNetworkError(errorCode: Int): Boolean = errorCode in
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED..PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE &&
        errorCode !in PERMANENT_IO_CODES

    private val PERMANENT_IO_CODES = setOf(
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
        PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
    )
}
