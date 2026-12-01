package com.c0replayer.core.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.c0replayer.core.player.audio.AudioDelayProcessor
import com.google.common.truth.Truth.assertThat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AudioDelayProcessorTest {
    // 48 kHz, Stereo, 16 Bit → 4 Bytes pro Frame, 48 Frames pro Millisekunde
    private val format = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)

    private fun processor(delayMs: Int) = AudioDelayProcessor().apply {
        delayMs.let { this.delayMs = it }
        configure(format)
        flush(AudioProcessor.StreamMetadata.DEFAULT)
    }

    private fun frames(count: Int, value: Short = 1000): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())
        repeat(count * 2) { buffer.putShort(value) }
        buffer.flip()
        return buffer
    }

    private fun AudioDelayProcessor.process(input: ByteBuffer): ShortArray {
        queueInput(input)
        val out = getOutput().order(ByteOrder.nativeOrder())
        return ShortArray(out.remaining() / 2) { out.short }
    }

    @Test
    fun clampsToSupportedRange() {
        val p = AudioDelayProcessor()
        p.delayMs = 5000
        assertThat(p.delayMs).isEqualTo(2000)
        p.delayMs = -5000
        assertThat(p.delayMs).isEqualTo(-2000)
    }

    @Test
    fun zeroDelay_passesAudioThrough() {
        val p = processor(0)
        assertThat(p.isActive).isTrue()
        val out = p.process(frames(480))
        assertThat(out.size).isEqualTo(480 * 2)
        assertThat(out.all { it == 1000.toShort() }).isTrue()
    }

    @Test
    fun positiveDelay_prependsSilenceOnce() {
        val p = processor(100) // 100 ms = 4800 Frames
        val first = p.process(frames(1000))
        assertThat(first.size).isEqualTo((4800 + 1000) * 2)
        assertThat(first.take(4800 * 2).all { it == 0.toShort() }).isTrue()
        assertThat(first.drop(4800 * 2).all { it == 1000.toShort() }).isTrue()

        val second = p.process(frames(1000))
        assertThat(second.size).isEqualTo(1000 * 2) // Delay ist bereits angewendet
    }

    @Test
    fun negativeDelay_dropsFramesAcrossBuffers() {
        val p = processor(-50) // 2400 Frames verwerfen
        assertThat(p.process(frames(1000))).isEmpty()
        assertThat(p.process(frames(1000))).isEmpty()
        assertThat(p.process(frames(1000)).size).isEqualTo(600 * 2)
        assertThat(p.process(frames(1000)).size).isEqualTo(1000 * 2)
    }

    @Test
    fun liveChange_appliesOnlyDifference() {
        val p = processor(100)
        p.process(frames(100))
        p.delayMs = 150 // +50 ms → 2400 zusätzliche Frames Stille
        assertThat(p.process(frames(100)).size).isEqualTo((2400 + 100) * 2)
        p.delayMs = 120 // -30 ms → 1440 Frames verwerfen
        assertThat(p.process(frames(2000)).size).isEqualTo((2000 - 1440) * 2)
    }

    @Test
    fun flush_reappliesDelayAfterSeek() {
        val p = processor(20) // 960 Frames
        p.process(frames(10))
        p.flush(AudioProcessor.StreamMetadata.DEFAULT)
        assertThat(p.process(frames(10)).size).isEqualTo((960 + 10) * 2)
    }

    @Test
    fun reset_keepsUserDelayAndReappliesIt() {
        val p = processor(100) // 4800 Frames
        p.process(frames(10))
        p.reset() // z. B. Sink-Reset bei Format-/Tonspurwechsel
        assertThat(p.delayMs).isEqualTo(100)

        p.configure(format)
        p.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val out = p.process(frames(10))
        assertThat(out.size).isEqualTo((4800 + 10) * 2)
        assertThat(out.take(4800 * 2).all { it == 0.toShort() }).isTrue()
    }

    @Test
    fun largeDelay_writesSilenceInBlocks() {
        val p = processor(2000) // 96000 Frames = 384000 Bytes Stille, deutlich mehr als ein Block
        val out = p.process(frames(3, value = 7))
        assertThat(out.size).isEqualTo((96_000 + 3) * 2)
        assertThat(out.take(96_000 * 2).all { it == 0.toShort() }).isTrue()
        assertThat(out.drop(96_000 * 2).all { it == 7.toShort() }).isTrue()
    }

    @Test
    fun unsupportedEncoding_makesProcessorInactive() {
        val p = AudioDelayProcessor()
        p.configure(AudioProcessor.AudioFormat(48_000, 6, C.ENCODING_E_AC3))
        assertThat(p.isActive).isFalse()
    }
}
