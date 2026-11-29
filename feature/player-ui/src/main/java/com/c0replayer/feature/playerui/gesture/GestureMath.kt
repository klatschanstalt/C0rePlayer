package com.c0replayer.feature.playerui.gesture

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Achse, auf der eine Wischgeste eingerastet ist. */
enum class GestureAxis { NONE, HORIZONTAL, VERTICAL }

/** Bildschirmhälfte, in der eine vertikale Geste begonnen hat (links Helligkeit, rechts Lautstärke). */
enum class GestureZone { LEFT, RIGHT }

/**
 * Reine Gesten-Mathematik des Players – ohne Android-Abhängigkeiten und damit auf der JVM testbar.
 * Alle Pegel (Helligkeit, Lautstärke) sind auf `0f..1f` normiert.
 */
object GestureMath {
    /** Wischen über die volle Breite entspricht diesem Spulweg. */
    const val SEEK_FULL_WIDTH_MS: Long = 120_000L

    /** Helligkeit, die nie unterschritten wird (sonst wäre das Bild komplett schwarz). */
    const val MIN_BRIGHTNESS: Float = 0.01f

    /** Wischen über die volle Höhe ändert den Pegel um diesen Betrag. */
    const val LEVEL_PER_FULL_HEIGHT: Float = 1.0f

    /**
     * Bestimmt die Wischrichtung aus der bisher zurückgelegten Strecke. Solange weder [dx] noch [dy] die
     * Schwelle [slop] überschreiten, ist die Richtung noch offen ([GestureAxis.NONE]).
     */
    fun detectAxis(dx: Float, dy: Float, slop: Float): GestureAxis {
        val ax = abs(dx)
        val ay = abs(dy)
        if (ax <= slop && ay <= slop) return GestureAxis.NONE
        return if (ax > ay) GestureAxis.HORIZONTAL else GestureAxis.VERTICAL
    }

    /** Linke Hälfte → Helligkeit, rechte Hälfte → Lautstärke. */
    fun zoneFor(x: Float, width: Float): GestureZone =
        if (width <= 0f || x < width / 2f) GestureZone.LEFT else GestureZone.RIGHT

    /**
     * Neuer Pegel nach einer vertikalen Wischstrecke [dragDy] (in px, nach unten positiv) auf einer Fläche
     * der Höhe [height]. Nach oben wischen erhöht den Pegel. Ergebnis wird auf [min]..1 geklemmt.
     */
    fun adjustLevel(start: Float, dragDy: Float, height: Float, min: Float = 0f): Float {
        if (height <= 0f) return start.coerceIn(min, 1f)
        val delta = -dragDy / height * LEVEL_PER_FULL_HEIGHT
        return (start + delta).coerceIn(min, 1f)
    }

    /** Pegel als ganze Prozentzahl (0..100). */
    fun percent(level: Float): Int = (level.coerceIn(0f, 1f) * 100f).roundToInt()

    /** Normierter Pegel → Lautstärkestufe des `AudioManager` (0..[maxVolume]). */
    fun volumeIndex(level: Float, maxVolume: Int): Int {
        if (maxVolume <= 0) return 0
        return (level.coerceIn(0f, 1f) * maxVolume).roundToInt().coerceIn(0, maxVolume)
    }

    /** Lautstärkestufe → normierter Pegel. */
    fun volumeLevel(index: Int, maxVolume: Int): Float =
        if (maxVolume <= 0) 0f else (index.toFloat() / maxVolume).coerceIn(0f, 1f)

    /**
     * Startwert der Helligkeit: Ein gesetzter Fensterwert (`0..1`) hat Vorrang, sonst wird die
     * Systemhelligkeit (`0..255`) umgerechnet; fehlt auch diese, gilt 50 %.
     */
    fun initialBrightness(windowBrightness: Float, systemBrightness: Int?): Float = when {
        windowBrightness in 0f..1f -> windowBrightness.coerceAtLeast(MIN_BRIGHTNESS)
        systemBrightness != null -> (systemBrightness / 255f).coerceIn(MIN_BRIGHTNESS, 1f)
        else -> 0.5f
    }

    /** Mindestanteil der Breite, ab dem eine horizontale Live-Geste einen Senderwechsel auslöst. */
    const val ZAP_THRESHOLD: Float = 0.18f

    /**
     * Senderwechsel bei Live-Streams: Wischen nach links → nächster Sender (+1), nach rechts → vorheriger (-1).
     * Unterhalb von [threshold] × Breite passiert nichts (0), damit versehentliche Gesten ignoriert werden.
     */
    fun zapStep(dragDx: Float, width: Float, threshold: Float = ZAP_THRESHOLD): Int {
        if (width <= 0f || abs(dragDx) < width * threshold) return 0
        return if (dragDx < 0) 1 else -1
    }

    /**
     * Zielposition nach einer horizontalen Wischstrecke [dragDx] (px, nach rechts positiv) auf einer Fläche
     * der Breite [width]. Volle Breite entspricht [SEEK_FULL_WIDTH_MS]. Ist [durationMs] bekannt (> 0), wird
     * auf `0..durationMs` geklemmt, sonst nur nach unten auf 0.
     */
    fun seekTarget(startPositionMs: Long, dragDx: Float, width: Float, durationMs: Long): Long {
        if (width <= 0f) return startPositionMs
        val delta = (dragDx / width * SEEK_FULL_WIDTH_MS).roundToLong()
        val target = startPositionMs + delta
        return if (durationMs > 0) target.coerceIn(0L, durationMs) else target.coerceAtLeast(0L)
    }
}
