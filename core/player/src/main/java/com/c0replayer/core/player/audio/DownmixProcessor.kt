package com.c0replayer.core.player.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/** Koeffizienten für das Herunter mischen auf Stereo (reine Funktion, JVM-testbar). */
object DownmixMatrix {
    private const val CENTER = 0.707f
    private const val SURROUND = 0.707f
    private const val GAIN = 0.5f

    /**
     * Matrix `[Ausgangskanal][Eingangskanal]` für 6 (5.1: L R C LFE Ls Rs) und 8 Kanäle (7.1; Paare 4/5 und 6/7 als
     * Surround); `null` für alle anderen Kanalzahlen. Der LFE-Kanal wird verworfen, der Pegel leicht gesenkt.
     */
    fun stereoCoefficients(inputChannels: Int): Array<FloatArray>? {
        if (inputChannels != 6 && inputChannels != 8) return null
        val left = FloatArray(inputChannels)
        val right = FloatArray(inputChannels)
        left[0] = GAIN
        right[1] = GAIN
        left[2] = GAIN * CENTER
        right[2] = GAIN * CENTER
        val surroundWeight = if (inputChannels == 6) SURROUND else SURROUND / 2f
        var ch = 4
        while (ch + 1 < inputChannels) {
            left[ch] = GAIN * surroundWeight
            right[ch + 1] = GAIN * surroundWeight
            ch += 2
        }
        return arrayOf(left, right)
    }
}

/**
 * Mischt 5.1/7.1-PCM (16 Bit oder Float) auf Stereo herunter, wenn [enabled] beim Konfigurieren des Audio-Sinks
 * gesetzt ist; sonst inaktiv. Eine Änderung wirkt ab der nächsten Sink-Konfiguration (neuer Inhalt/Formatwechsel).
 * Passthrough und andere Kanalzahlen bleiben unberührt.
 */
@UnstableApi
class DownmixProcessor : BaseAudioProcessor() {

    @Volatile
    var enabled: Boolean = false

    private var matrix: Array<FloatArray>? = null

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        matrix = null
        val encodingOk = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT || inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!enabled || !encodingOk) return AudioFormat.NOT_SET
        val m = DownmixMatrix.stereoCoefficients(inputAudioFormat.channelCount) ?: return AudioFormat.NOT_SET
        matrix = m
        return AudioFormat(inputAudioFormat.sampleRate, 2, inputAudioFormat.encoding)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val m = matrix ?: return
        val inCh = inputAudioFormat.channelCount
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val bytesPerSample = if (isFloat) 4 else 2
        val frames = (inputBuffer.limit() - inputBuffer.position()) / (bytesPerSample * inCh)
        if (frames <= 0) return
        val out = replaceOutputBuffer(frames * 2 * bytesPerSample)
        val frame = FloatArray(inCh)
        repeat(frames) {
            for (c in 0 until inCh) {
                frame[c] = if (isFloat) inputBuffer.getFloat() else inputBuffer.getShort() / 32768f
            }
            for (o in 0 until 2) {
                var sum = 0f
                for (c in 0 until inCh) sum += frame[c] * m[o][c]
                val v = sum.coerceIn(-1f, 1f)
                if (isFloat) out.putFloat(v) else out.putShort((v * 32767f).toInt().toShort())
            }
        }
        out.flip()
    }
}
