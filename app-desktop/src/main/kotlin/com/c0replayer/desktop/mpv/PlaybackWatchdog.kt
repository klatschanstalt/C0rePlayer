package com.c0replayer.desktop.mpv

import kotlin.math.min

/** Eingaben fuer [PlaybackWatchdog.onTick]; Zeiten in Millisekunden einer beliebigen monotonen Uhr. */
data class WatchdogInput(
    val nowMs: Long,
    val positionSec: Double,
    val paused: Boolean,
    val pausedForCache: Boolean,
    val loaded: Boolean,
    /** Dateiende ohne Fehler (eof-reached). */
    val eof: Boolean,
    /** END_FILE mit Fehler seit dem letzten Tick. */
    val error: Boolean,
    val isLive: Boolean,
    val hasVideo: Boolean = true,
)

sealed interface WatchdogAction {
    data object None : WatchdogAction

    /** Nach [delayMs] dieselbe URL erneut laden (Versuch [attempt] von [max]). */
    data class Reconnect(val attempt: Int, val max: Int, val delayMs: Long) : WatchdogAction

    /** Versuche erschoepft. */
    data object GiveUp : WatchdogAction
}

/** Exponential Backoff 0,5 s, 1 s, 2 s ... bis 16 s. */
fun reconnectDelayMs(attempt: Int): Long = min(16_000L, 500L shl (attempt - 1).coerceIn(0, 20))

/**
 * Reine Zustandsmaschine fuer Smart-Reconnect: erkennt Fehler-Ende und Stillstand (Live: Position steigt > 15 s nicht,
 * Cache-Pause > 20 s), antwortet mit Backoff-Neuladen. VOD-Ende ohne Fehler ist kein Fehler. Zaehler wird nach 30 s
 * stabiler Wiedergabe zurueckgesetzt.
 */
class PlaybackWatchdog(
    private val enabled: Boolean,
    private val maxAttempts: Int,
    private val stallLiveMs: Long = 15_000,
    private val stallCacheMs: Long = 20_000,
    private val stableResetMs: Long = 30_000,
) {
    var attempts = 0
        private set

    private var lastPos = Double.NaN
    private var progressAtMs = -1L
    private var cacheSinceMs = -1L
    private var stableSinceMs = -1L
    private var pendingUntilMs = -1L

    /** Nach jedem (Neu-)Laden aufrufen, damit alte Messwerte keinen Fehlalarm ausloesen. */
    fun onLoadStarted(nowMs: Long) {
        lastPos = Double.NaN
        progressAtMs = nowMs
        cacheSinceMs = -1
        stableSinceMs = -1
    }

    fun onTick(i: WatchdogInput): WatchdogAction {
        if (!enabled) return WatchdogAction.None
        if (pendingUntilMs >= 0) {
            if (i.nowMs < pendingUntilMs) return WatchdogAction.None
            pendingUntilMs = -1
        }
        if (i.error) return fail(i.nowMs)
        if (i.eof) return WatchdogAction.None
        // Noch nicht geladen: nur Live-Verbindungsaufbau ueberwachen (VOD zeigt seinen Fehler selbst).
        if (!i.loaded && !i.isLive) return WatchdogAction.None
        return stallCheck(i)
    }

    private fun stallCheck(i: WatchdogInput): WatchdogAction {
        if (progressAtMs < 0) progressAtMs = i.nowMs
        if (i.paused && !i.pausedForCache) {
            progressAtMs = i.nowMs
            cacheSinceMs = -1
            stableSinceMs = -1
            return WatchdogAction.None
        }
        if (i.pausedForCache) {
            if (cacheSinceMs < 0) cacheSinceMs = i.nowMs
            stableSinceMs = -1
            if (i.nowMs - cacheSinceMs > stallCacheMs) return fail(i.nowMs)
            return WatchdogAction.None
        }
        cacheSinceMs = -1
        // Audio-only: Position steigt trotzdem; es werden keine Frames geprueft.
        val advanced = lastPos.isNaN() || i.positionSec > lastPos + 0.01
        lastPos = i.positionSec
        if (advanced) {
            progressAtMs = i.nowMs
            if (stableSinceMs < 0) stableSinceMs = i.nowMs
            if (i.nowMs - stableSinceMs >= stableResetMs) attempts = 0
            return WatchdogAction.None
        }
        stableSinceMs = -1
        // VOD: Stillstand ohne Cache-Pause ist selten ein Verbindungsproblem; nur Live wird ueberwacht.
        if (i.isLive && i.nowMs - progressAtMs > stallLiveMs) return fail(i.nowMs)
        return WatchdogAction.None
    }

    private fun fail(nowMs: Long): WatchdogAction {
        if (attempts >= maxAttempts) return WatchdogAction.GiveUp
        attempts++
        val delay = reconnectDelayMs(attempts)
        pendingUntilMs = nowMs + delay
        onLoadStarted(nowMs + delay)
        return WatchdogAction.Reconnect(attempts, maxAttempts, delay)
    }
}
