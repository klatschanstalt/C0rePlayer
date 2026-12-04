package com.c0replayer.core.player.engine

import com.c0replayer.core.player.reconnect.ReconnectBackoff

/**
 * Zustandsmaschine zur Erkennung hängender Wiedergabe – rein, ohne Android/Media3-Abhängigkeit, mit
 * injizierbarer Uhr. Die Engine ruft [check] regelmäßig (alle ~500 ms) mit einer Momentaufnahme des Players auf.
 *
 * Erkannte Stillstände:
 * - [Kind.BUFFERING]: zu lange im Zustand „Puffern“ (Live [Config.liveBufferingMs], VOD [Config.vodBufferingMs]),
 * - [Kind.POSITION_FROZEN]: nur Live – Zustand „bereit“ und Wiedergabe gewünscht, aber die Position bewegt sich nicht,
 * - [Kind.FRAMES_FROZEN]: Bild eingefroren (keine neuen gerenderten Frames), obwohl Wiedergabe läuft und ein
 *   Video aktiv ist (z. B. hängender Hardware-Decoder bei weiterlaufendem Ton).
 *
 * Nach einer Erkennung beginnt das Zeitfenster neu; jeder Treffer erhöht den Versuchszähler und liefert eine
 * Backoff-Wartezeit (0,5 s bis 16 s). Ist [Config.maxAttempts] überschritten, meldet [Verdict.exhausted] das
 * Aufgeben bzw. den Failover. Der Zähler wird zurückgesetzt, sobald die Wiedergabe [Config.healthyResetMs] lang
 * ungestört läuft. Die Reaktion (Neuaufbau, Failover) bleibt Sache der Engine; echte Player-Fehler
 * (Load-Error-Policy/RecoveryPolicy) behalten ihren eigenen Pfad und Zähler.
 */
class StallWatchdog(
    private val clockMs: () -> Long,
    private val config: Config = Config(),
) {
    data class Config(
        val liveBufferingMs: Long = 15_000,
        val vodBufferingMs: Long = 20_000,
        val positionFrozenMs: Long = 10_000,
        val framesFrozenMs: Long = 12_000,
        val healthyResetMs: Long = 10_000,
        val maxAttempts: Int = 8,
        val backoff: ReconnectBackoff = ReconnectBackoff(),
    )

    enum class Phase { IDLE, BUFFERING, READY }

    enum class Kind { BUFFERING, POSITION_FROZEN, FRAMES_FROZEN }

    /**
     * Momentaufnahme des Players. [renderedFrames] ist der Zähler gerenderter Video-Frames; [videoActive] nur
     * `true`, wenn ein Video ausgewählt ist und eine Oberfläche existiert (sonst friert das Bild legitim ein,
     * etwa bei reiner Tonwiedergabe im Hintergrund).
     */
    data class Sample(
        val phase: Phase,
        val playWhenReady: Boolean,
        val isLive: Boolean,
        val positionMs: Long,
        val renderedFrames: Long = 0,
        val videoActive: Boolean = false,
    )

    data class Verdict(val kind: Kind, val attempt: Int, val delayMs: Long, val exhausted: Boolean)

    private var attempt = 0
    private var bufferingSince: Long? = null
    private var readySince: Long? = null
    private var lastPosition = Long.MIN_VALUE
    private var lastPositionChangeAt = 0L
    private var lastFrames = -1L
    private var lastFramesChangeAt = 0L

    /** Aktueller Versuchszähler (0 = ungestört). */
    val attempts: Int get() = attempt

    /** Bei neuem Inhalt: Zähler und alle Zeitfenster zurücksetzen. */
    fun reset() {
        attempt = 0
        clearTracking()
    }

    /** Liefert einen [Verdict], wenn ein Stillstand erkannt wurde, sonst `null`. */
    fun check(sample: Sample): Verdict? {
        val now = clockMs()
        if (sample.phase == Phase.IDLE || !sample.playWhenReady) {
            clearTracking()
            return null
        }
        if (sample.phase == Phase.BUFFERING) {
            readySince = null
            lastPosition = Long.MIN_VALUE
            lastFrames = -1L
            val since = bufferingSince ?: now.also { bufferingSince = it }
            val limit = if (sample.isLive) config.liveBufferingMs else config.vodBufferingMs
            return if (now - since >= limit) trigger(Kind.BUFFERING) else null
        }

        // READY und Wiedergabe gewünscht.
        bufferingSince = null
        val ready = readySince ?: now.also {
            readySince = it
            lastPositionChangeAt = it
            lastFramesChangeAt = it
        }
        if (sample.positionMs != lastPosition) {
            lastPosition = sample.positionMs
            lastPositionChangeAt = now
        }
        if (!sample.videoActive) {
            lastFrames = -1L
        } else if (sample.renderedFrames != lastFrames) {
            lastFrames = sample.renderedFrames
            lastFramesChangeAt = now
        }

        if (sample.isLive && now - lastPositionChangeAt >= config.positionFrozenMs) return trigger(Kind.POSITION_FROZEN)
        if (sample.videoActive && now - lastFramesChangeAt >= config.framesFrozenMs) return trigger(Kind.FRAMES_FROZEN)
        if (attempt > 0 && now - ready >= config.healthyResetMs) attempt = 0
        return null
    }

    private fun trigger(kind: Kind): Verdict {
        attempt++
        val verdict = Verdict(
            kind = kind,
            attempt = attempt,
            delayMs = config.backoff.delayFor(attempt),
            exhausted = attempt > config.maxAttempts,
        )
        clearTracking()
        return verdict
    }

    private fun clearTracking() {
        bufferingSince = null
        readySince = null
        lastPosition = Long.MIN_VALUE
        lastFrames = -1L
    }
}
