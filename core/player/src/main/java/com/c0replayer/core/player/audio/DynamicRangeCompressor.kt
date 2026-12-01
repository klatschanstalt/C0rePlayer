package com.c0replayer.core.player.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/**
 * „Nachtmodus“: Lautheitsangleichung durch Dynamikkompression mit Begrenzer. Leise Passagen (Dialoge)
 * werden angehoben, laute (Explosionen, Werbung) abgesenkt – praktisch bei geringer Lautstärke und bei
 * Sendern mit stark schwankendem Pegel.
 *
 * Feed-forward-Kompressor auf dem Spitzenpegel aller Kanäle eines Frames (gekoppelt, damit das Stereobild
 * erhalten bleibt): Schwelle [THRESHOLD_DB], Verhältnis [RATIO]:1, Aufholverstärkung [MAKEUP_DB], danach
 * Begrenzung auf [CEILING_DB]. Gilt für PCM 16 Bit/Float; Passthrough (AC-3/E-AC-3/DTS an den AV-Receiver)
 * bleibt unberührt, dort regelt der Receiver. [enabled] lässt sich während der Wiedergabe umschalten.
 */
@UnstableApi
class DynamicRangeCompressor : BaseAudioProcessor() {

    @Volatile
    var enabled: Boolean = false

    private var envelope = 0f
    private var attackCoefficient = 0f
    private var releaseCoefficient = 0f

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioFormat.NOT_SET
        }
        attackCoefficient = coefficient(ATTACK_MS, inputAudioFormat.sampleRate)
        releaseCoefficient = coefficient(RELEASE_MS, inputAudioFormat.sampleRate)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val output = replaceOutputBuffer(size)
        if (!enabled) {
            output.put(inputBuffer)
            output.flip()
            return
        }
        val channels = inputAudioFormat.channelCount
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            processPcm16(inputBuffer, output, channels)
        } else {
            processFloat(inputBuffer, output, channels)
        }
        output.flip()
    }

    private fun processPcm16(input: ByteBuffer, output: ByteBuffer, channels: Int) {
        val frameBytes = channels * 2
        while (input.remaining() >= frameBytes) {
            val start = input.position()
            var peak = 0f
            for (c in 0 until channels) peak = max(peak, abs(input.getShort(start + c * 2) / PCM16_SCALE))
            val gain = gainFor(peak)
            for (c in 0 until channels) {
                val sample = input.getShort(start + c * 2) * gain
                output.putShort(sample.coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat()).toInt().toShort())
            }
            input.position(start + frameBytes)
        }
        if (input.hasRemaining()) output.put(input) // unvollständiger Rest-Frame (kommt praktisch nicht vor)
    }

    private fun processFloat(input: ByteBuffer, output: ByteBuffer, channels: Int) {
        val frameBytes = channels * 4
        while (input.remaining() >= frameBytes) {
            val start = input.position()
            var peak = 0f
            for (c in 0 until channels) peak = max(peak, abs(input.getFloat(start + c * 4)))
            val gain = gainFor(peak)
            for (c in 0 until channels) output.putFloat((input.getFloat(start + c * 4) * gain).coerceIn(-1f, 1f))
            input.position(start + frameBytes)
        }
        if (input.hasRemaining()) output.put(input)
    }

    /** Verstärkungsfaktor für einen Frame mit Spitzenpegel [peak] (0 … 1); aktualisiert die Hüllkurve. */
    internal fun gainFor(peak: Float): Float {
        val coefficient = if (peak > envelope) attackCoefficient else releaseCoefficient
        envelope = coefficient * envelope + (1f - coefficient) * peak
        return staticGainLinear(envelope)
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        envelope = 0f
    }

    override fun onReset() {
        envelope = 0f
    }

    companion object {
        const val THRESHOLD_DB = -30f
        const val RATIO = 3f
        const val MAKEUP_DB = 9f
        const val CEILING_DB = -1f
        private const val ATTACK_MS = 5f
        private const val RELEASE_MS = 250f
        private const val PCM16_SCALE = 32768f
        private const val SILENCE_DB = -100f

        /** Statische Kennlinie: Verstärkung (linear) für einen Hüllkurvenpegel (linear). */
        fun staticGainLinear(level: Float): Float {
            val levelDb = if (level <= 0f) SILENCE_DB else max(SILENCE_DB, 20f * log10(level))
            val over = levelDb - THRESHOLD_DB
            var gainDb = MAKEUP_DB - if (over > 0f) over * (1f - 1f / RATIO) else 0f
            val outputDb = levelDb + gainDb
            if (outputDb > CEILING_DB) gainDb -= outputDb - CEILING_DB
            return 10f.pow(gainDb / 20f)
        }

        private fun coefficient(timeMs: Float, sampleRate: Int): Float =
            if (sampleRate <= 0) 0f else exp(-1f / (timeMs / 1000f * sampleRate))
    }
}
