package com.c0replayer.core.player.audio

import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer

/**
 * „Lautstärke angleichen“: Android-Systemeffekt auf der Audio-Session des Players.
 *
 * Bevorzugt [DynamicsProcessing] (API 28+, hier minSdk 29) mit einem konservativen Kompressor (Schwelle −24 dB,
 * Verhältnis 2:1, +4 dB Aufholverstärkung) und einem Limiter bei −1 dB; Fallback [LoudnessEnhancer]
 * (+3 dB Zielpegel-Anhebung ohne Dynamikbearbeitung), falls der Effekt nicht erzeugt werden kann (manche
 * Geräte/Passthrough-Ausgaben). Schlägt beides fehl, bleibt die Wiedergabe unverändert.
 *
 * Der Effekt hängt an der `audioSessionId`; bei neuer Session ([attach]) wird der alte freigegeben. [release]
 * muss beim Freigeben des Players aufgerufen werden.
 */
class LoudnessNormalizer {

    private var effect: AudioEffect? = null
    private var sessionId: Int = 0

    @Volatile
    var enabled: Boolean = false
        set(value) {
            field = value
            apply()
        }

    /** Verbindet den Normalisierer mit einer (neuen) Audio-Session; `0` = keine Session. */
    fun attach(audioSessionId: Int) {
        if (audioSessionId == sessionId && (effect != null || audioSessionId == 0)) return
        releaseEffect()
        sessionId = audioSessionId
        apply()
    }

    private fun apply() {
        if (!enabled || sessionId == 0) {
            effect?.let { e -> runCatching { e.setEnabled(false) } }
            if (!enabled) releaseEffect()
            return
        }
        val current = effect
        if (current != null) {
            runCatching { current.setEnabled(true) }
            return
        }
        effect = createDynamics(sessionId) ?: createEnhancer(sessionId)
    }

    private fun createDynamics(session: Int): AudioEffect? = runCatching {
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            CHANNELS,
            /* preEqInUse = */ false, /* preEqBandCount = */ 0,
            /* mbcInUse = */ true, /* mbcBandCount = */ 1,
            /* postEqInUse = */ false, /* postEqBandCount = */ 0,
            /* limiterInUse = */ true,
        ).build()
        val processing = DynamicsProcessing(0, session, config)
        for (channel in 0 until CHANNELS) {
            val band = processing.getMbcBandByChannelIndex(channel, 0)
            band.setEnabled(true)
            band.setCutoffFrequency(20_000f)
            band.setAttackTime(20f)
            band.setReleaseTime(250f)
            band.setRatio(COMPRESSOR_RATIO)
            band.setThreshold(COMPRESSOR_THRESHOLD_DB)
            band.setKneeWidth(6f)
            band.setPostGain(COMPRESSOR_MAKEUP_DB)
            processing.setMbcBandByChannelIndex(channel, 0, band)
            val limiter = processing.getLimiterByChannelIndex(channel)
            limiter.setEnabled(true)
            limiter.setAttackTime(1f)
            limiter.setReleaseTime(60f)
            limiter.setRatio(10f)
            limiter.setThreshold(LIMITER_THRESHOLD_DB)
            limiter.setPostGain(0f)
            processing.setLimiterByChannelIndex(channel, limiter)
        }
        processing.setEnabled(true)
        processing
    }.getOrNull()

    private fun createEnhancer(session: Int): AudioEffect? = runCatching {
        LoudnessEnhancer(session).apply {
            setTargetGain(ENHANCER_GAIN_MB)
            setEnabled(true)
        }
    }.getOrNull()

    private fun releaseEffect() {
        effect?.let { runCatching { it.release() } }
        effect = null
    }

    /** Gibt den Effekt frei (beim Release des Players). */
    fun release() {
        releaseEffect()
        sessionId = 0
    }

    companion object {
        private const val CHANNELS = 2
        const val COMPRESSOR_THRESHOLD_DB = -24f
        const val COMPRESSOR_RATIO = 2f
        const val COMPRESSOR_MAKEUP_DB = 4f
        const val LIMITER_THRESHOLD_DB = -1f

        /** Zielpegel-Anhebung des Fallbacks in Millibel (+3 dB). */
        const val ENHANCER_GAIN_MB = 300
    }
}
