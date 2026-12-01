package com.c0replayer.core.player.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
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
 * angewendeten Wert eingefügt bzw. verworfen. Nach einem Seek (flush) oder einem Reset des Audio-Sinks
 * (z. B. Formatwechsel, Tonspurwechsel) wird der vom Nutzer gewählte Delay erneut angewendet – nur die
 * internen Zähler werden zurückgesetzt, der Zielwert bleibt erhalten.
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
            writeSilence(output, silenceBytes)
            appliedFrames += diff
        }
        output.put(inputBuffer)
        output.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        appliedFrames = 0
    }

    /** Der Zielwert ([delayMs]) bleibt bewusst erhalten – er gehört dem Nutzer, nicht dem Sink-Zustand. */
    override fun onReset() {
        appliedFrames = 0
    }

    /** Schreibt [byteCount] Null-Bytes blockweise statt Byte für Byte. */
    private fun writeSilence(output: ByteBuffer, byteCount: Int) {
        var remaining = byteCount
        while (remaining > 0) {
            val chunk = min(remaining, SILENCE_BLOCK.size)
            output.put(SILENCE_BLOCK, 0, chunk)
            remaining -= chunk
        }
    }

    companion object {
        const val MIN_DELAY_MS = -2000
        const val MAX_DELAY_MS = 2000

        /** Gemeinsamer, nie beschriebener Null-Block (PCM-Stille ist bei 16 Bit und Float jeweils 0). */
        private val SILENCE_BLOCK = ByteArray(8 * 1024)
    }
}
