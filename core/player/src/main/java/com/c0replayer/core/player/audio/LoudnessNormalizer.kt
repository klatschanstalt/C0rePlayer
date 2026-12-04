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
    private var activeLoudness = false
    private var activeDialog = false

    @Volatile
    var enabled: Boolean = false
        set(value) {
            field = value
            apply()
        }

    /**
     * Dialog-Verstärkung: Equalizer-Anhebung (+[DIALOG_GAIN_DB] dB) im Band 1,5-4 kHz (Mitte rund 2,5 kHz) über
     * [DynamicsProcessing] (Post-EQ) mit Limiter gegen Übersteuern. Nur PCM; ohne den Effekt bleibt der Ton unverändert.
     */
    @Volatile
    var dialogBoost: Boolean = false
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
        val loudness = enabled
        val dialog = dialogBoost
        if ((!loudness && !dialog) || sessionId == 0) {
            effect?.let { e -> runCatching { e.setEnabled(false) } }
            if (!loudness && !dialog) releaseEffect()
            return
        }
        val current = effect
        if (current != null && activeLoudness == loudness && activeDialog == dialog) {
            runCatching { current.setEnabled(true) }
            return
        }
        releaseEffect()
        effect = createDynamics(sessionId, loudness, dialog) ?: if (loudness) createEnhancer(sessionId) else null
        activeLoudness = loudness
        activeDialog = dialog
    }

    private fun createDynamics(session: Int, loudness: Boolean, dialog: Boolean): AudioEffect? = runCatching {
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            CHANNELS,
            /* preEqInUse = */ false, /* preEqBandCount = */ 0,
            /* mbcInUse = */ loudness, /* mbcBandCount = */ if (loudness) 1 else 0,
            /* postEqInUse = */ dialog, /* postEqBandCount = */ if (dialog) DIALOG_BAND_CUTOFFS_HZ.size else 0,
            /* limiterInUse = */ true,
        ).build()
        val processing = DynamicsProcessing(0, session, config)
        for (channel in 0 until CHANNELS) {
            if (loudness) {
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
            }
            if (dialog) {
                DIALOG_BAND_CUTOFFS_HZ.forEachIndexed { i, cutoff ->
                    val gain = if (i == DIALOG_BAND_INDEX) DIALOG_GAIN_DB else 0f
                    processing.setPostEqBandByChannelIndex(channel, i, DynamicsProcessing.EqBand(true, cutoff, gain))
                }
            }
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

        /** Obere Bandkanten des 3-Band-Post-EQ der Dialog-Verstärkung (Mittelband 1,5-4 kHz). */
        val DIALOG_BAND_CUTOFFS_HZ = floatArrayOf(1_500f, 4_000f, 20_000f)
        const val DIALOG_BAND_INDEX = 1
        const val DIALOG_GAIN_DB = 4f

        /** Zielpegel-Anhebung des Fallbacks in Millibel (+3 dB). */
        const val ENHANCER_GAIN_MB = 300
    }
}
