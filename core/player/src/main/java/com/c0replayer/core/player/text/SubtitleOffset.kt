package com.c0replayer.core.player.text

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import java.util.concurrent.atomic.AtomicLong

/**
 * Untertitel-Versatz für Media3 (das kein Cue-Offset anbietet). Positiv = Untertitel erscheinen später,
 * negativ = früher. Wird live geändert; der Wert gilt nur für die laufende Sitzung (wie auf dem Desktop `sub-delay`).
 */
class SubtitleOffset {
    private val offsetMs = AtomicLong(0)

    var delayMs: Long
        get() = offsetMs.get()
        set(value) = offsetMs.set(clamp(value))

    /** Verschiebung der Renderer-Position in Mikrosekunden. */
    internal val offsetUs: Long get() = offsetMs.get() * 1_000

    companion object {
        const val MIN_DELAY_MS = -10_000L
        const val MAX_DELAY_MS = 10_000L
        const val STEP_MS = 100L
        fun clamp(value: Long): Long = value.coerceIn(MIN_DELAY_MS, MAX_DELAY_MS)

        /** Position, mit der der Text-Renderer arbeitet: gegen den Versatz verschoben, nie negativ. */
        fun shiftedPositionUs(positionUs: Long, offsetUs: Long): Long = (positionUs - offsetUs).coerceAtLeast(0)
    }
}

/**
 * Hüllt einen Text-Renderer ein und verschiebt die Wiedergabeposition, mit der er Untertitel auswählt. Positiver
 * Versatz zeigt Cues später (Renderer „hinkt nach“); negativer zeigt sie früher – Text-Samples liegen dafür in der
 * Regel ausreichend weit im Puffer.
 */
@OptIn(UnstableApi::class)
class SubtitleOffsetRenderer(delegate: Renderer, private val offset: SubtitleOffset) : ForwardingRenderer(delegate) {
    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        super.render(SubtitleOffset.shiftedPositionUs(positionUs, offset.offsetUs), elapsedRealtimeUs)
    }
}
