package com.c0replayer.core.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.c0replayer.core.player.audio.DynamicRangeCompressor
import com.google.common.truth.Truth.assertThat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DynamicRangeCompressorTest {
    private val pcm16 = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)

    private fun compressor(enabled: Boolean, format: AudioProcessor.AudioFormat = pcm16) = DynamicRangeCompressor().apply {
        this.enabled = enabled
        configure(format)
        flush(AudioProcessor.StreamMetadata.DEFAULT)
    }

    /** Konstanter Pegel (Rechteck mit wechselndem Vorzeichen), damit die Hüllkurve einschwingt. */
    private fun pcm16Frames(count: Int, amplitude: Short): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())
        repeat(count) { i ->
            val value = if (i % 2 == 0) amplitude else (-amplitude).toShort()
            buffer.putShort(value)
            buffer.putShort(value)
        }
        buffer.flip()
        return buffer
    }

    private fun DynamicRangeCompressor.lastPeak(input: ByteBuffer): Int {
        queueInput(input)
        val out = getOutput().order(ByteOrder.nativeOrder())
        val samples = ShortArray(out.remaining() / 2) { out.short }
        return samples.takeLast(200).maxOf { abs(it.toInt()) }
    }

    private fun db(sample: Int) = 20 * log10(sample / 32768.0)

    @Test
    fun disabled_isBitExactPassthrough() {
        val input = pcm16Frames(1_000, 12_345)
        val expected = ByteArray(input.remaining()).also { input.duplicate().get(it) }
        val c = compressor(enabled = false)
        c.queueInput(input)
        val out = c.getOutput()
        val actual = ByteArray(out.remaining()).also { out.get(it) }
        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun quietSignal_isBoostedByMakeupGain() {
        val quiet: Short = 328 // ≈ -40 dBFS, unter der Schwelle
        val peak = compressor(enabled = true).lastPeak(pcm16Frames(48_000, quiet))
        assertThat(db(peak) - db(quiet.toInt())).isWithin(0.5).of(DynamicRangeCompressor.MAKEUP_DB.toDouble())
    }

    @Test
    fun loudSignal_isReducedAndNeverExceedsCeiling() {
        val loud: Short = 32_000 // ≈ -0.2 dBFS
        val peak = compressor(enabled = true).lastPeak(pcm16Frames(48_000, loud))
        assertThat(peak).isLessThan(loud.toInt())
        assertThat(db(peak)).isAtMost(DynamicRangeCompressor.CEILING_DB + 0.1)
    }

    @Test
    fun dynamicRange_shrinks() {
        val quietOut = compressor(enabled = true).lastPeak(pcm16Frames(48_000, 328))
        val loudOut = compressor(enabled = true).lastPeak(pcm16Frames(48_000, 32_000))
        val inputRange = db(32_000) - db(328)
        val outputRange = db(loudOut) - db(quietOut)
        // ≈ 40 dB → ≈ 20 dB (Verhältnis 3:1 oberhalb der Schwelle)
        assertThat(outputRange).isLessThan(inputRange * 0.6)
    }

    @Test
    fun staticCurve_matchesParameters() {
        // Unter der Schwelle: nur Aufholverstärkung.
        val below = DynamicRangeCompressor.staticGainLinear(0.001f) // -60 dBFS
        assertThat(20 * log10(below.toDouble())).isWithin(0.01).of(9.0)
        // -12 dBFS: 18 dB über Schwelle → 12 dB Reduktion → -3 dB Verstärkung.
        val above = DynamicRangeCompressor.staticGainLinear(0.25119f)
        assertThat(20 * log10(above.toDouble())).isWithin(0.05).of(-3.0)
    }

    @Test
    fun nonPcm_isInactive() {
        val c = DynamicRangeCompressor()
        c.configure(AudioProcessor.AudioFormat(48_000, 6, C.ENCODING_AC3))
        assertThat(c.isActive).isFalse()
    }
}
