package com.c0replayer.core.player.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * Verschiebt die Tonspur relativ zum Bild um -2000 ms bis +2000 ms (Lippensynchronität / Audio-Sync).
 *
 * Funktionsweise: Die Audio-Ausgabe ist in ExoPlayer die Master-Clock.
 * - **Positiver Delay** (Ton später): Es werden Stille-Frames vorangestellt → der Ton hinkt dem Bild nach.
 * - **Negativer Delay** (Ton früher): Es werden Frames verworfen → der Ton läuft dem Bild voraus.
 *
 * Der Delay kann während der Wiedergabe live geändert werden; es wird nur die Differenz zum bereits
 * angewendeten Wert eingefügt bzw. verworfen. Nach einem Seek (flush) wird der Delay neu angewendet.
 * Gilt für PCM (16 Bit / Float); bei Passthrough (z. B. Dolby Atmos via HDMI) ist der Prozessor inaktiv.
 */
@UnstableApi
class AudioDelayProcessor : BaseAudioProcessor() {

    @Volatile
    private var targetDelayMs: Int = 0

    /** Netto angewendete Verschiebung in Frames (positiv = eingefügte Stille, negativ = verworfene Frames). */
    private var appliedFrames: Long = 0

    var delayMs: Int
        get() = targetDelayMs
        set(value) {
            targetDelayMs = value.coerceIn(MIN_DELAY_MS, MAX_DELAY_MS)
        }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioFormat.NOT_SET // inaktiv statt Fehler: Passthrough/andere Formate bleiben unberührt
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytesPerFrame = inputAudioFormat.bytesPerFrame
        if (bytesPerFrame <= 0) return
        val targetFrames = targetDelayMs.toLong() * inputAudioFormat.sampleRate / 1000L
        val diff = targetFrames - appliedFrames

        if (diff < 0) {
            val available = inputBuffer.remaining() / bytesPerFrame
            val drop = min(-diff, available.toLong()).toInt()
            inputBuffer.position(inputBuffer.position() + drop * bytesPerFrame)
            appliedFrames -= drop
        }

        val silenceBytes = if (diff > 0) (diff * bytesPerFrame).toInt() else 0
        val remaining = inputBuffer.remaining()
        if (silenceBytes == 0 && remaining == 0) return

        val output = replaceOutputBuffer(silenceBytes + remaining)
        if (silenceBytes > 0) {
            repeat(silenceBytes) { output.put(0) }
            appliedFrames += diff
        }
        output.put(inputBuffer)
        output.flip()
    }

    override fun onFlush() {
        appliedFrames = 0
    }

    override fun onReset() {
        appliedFrames = 0
        targetDelayMs = 0
    }

    companion object {
        const val MIN_DELAY_MS = -2000
        const val MAX_DELAY_MS = 2000
    }
}
