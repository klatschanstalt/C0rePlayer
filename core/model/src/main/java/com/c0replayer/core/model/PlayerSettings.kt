package com.c0replayer.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class DecoderMode { HARDWARE_PREFERRED, HARDWARE_ONLY, SOFTWARE_PREFERRED }

@Serializable
enum class AspectMode { FIT, FILL, ZOOM }

/**
 * Anpassung der Bildwiederholrate an das Video: [OFF] nie, [SEAMLESS] nur ohne sichtbaren Umschaltvorgang
 * (Android `Surface.setFrameRate`), [ALWAYS] zusätzlich echter Display-Moduswechsel (v. a. Android TV;
 * kurzes Schwarzbild möglich).
 */
@Serializable
enum class FrameRateMode { OFF, SEAMLESS, ALWAYS }

/** Kanal-Layout der Tonausgabe: [AUTO] unverändert, [STEREO] Mehrkanalton auf Stereo herunter mischen. */
@Serializable
enum class ChannelLayout { AUTO, STEREO }

@Serializable
data class SubtitleStyle(
    val textSizeScale: Float = 1.0f,
    val textColor: Long = 0xFFFFFFFF,
    val backgroundColor: Long = 0x80000000,
    val edgeOutline: Boolean = true,
    val bottomPaddingFraction: Float = 0.08f,
)

@Serializable
data class PlayerSettings(
    val audioDelayMs: Int = 0,
    val preferredAudioLanguage: String? = null,
    val preferredSubtitleLanguage: String? = null,
    val subtitlesEnabled: Boolean = false,
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    val decoderMode: DecoderMode = DecoderMode.HARDWARE_PREFERRED,
    val aspectMode: AspectMode = AspectMode.FIT,
    val minBufferMs: Int = 15_000,
    val maxBufferMs: Int = 50_000,
    val smartReconnect: Boolean = true,
    val maxReconnectAttempts: Int = 8,
    val tunneling: Boolean = false,
    val autoEnterPip: Boolean = true,
    val seekIncrementMs: Int = 10_000,
    val epgGlobalOffsetMinutes: Int = 0,
    val frameRateMode: FrameRateMode = FrameRateMode.SEAMLESS,
    /** Nachtmodus: Lautheitsangleichung per Dynamikkompression (nur PCM, nicht bei Passthrough). */
    val nightMode: Boolean = false,
    /** Hintergrundwiedergabe (nur Ton) beim Verlassen des Players, statt Pause. */
    val backgroundPlayback: Boolean = false,
    /**
     * Lautstärke angleichen: Android-Systemeffekt (DynamicsProcessing, Fallback LoudnessEnhancer) mit
     * konservativem Kompressor/Limiter über die Audio-Session. Standard aus; unabhängig vom [nightMode].
     */
    val loudnessNormalization: Boolean = false,
    /** Bei endgültig nicht abspielbaren Streams im Overlay anbieten, den Stream in einer anderen App zu öffnen. */
    val offerExternalPlayerOnError: Boolean = false,
    /** Nur erzwungene (forced) Untertitel automatisch wählen; Standard aus. */
    val forcedSubtitlesOnly: Boolean = false,
    /** Dialog-Verstärkung (Equalizer-Anhebung um 2,5 kHz, nur PCM); Standard aus. */
    val dialogBoost: Boolean = false,
    /** Kanal-Layout; Standard [ChannelLayout.AUTO]. */
    val channelLayout: ChannelLayout = ChannelLayout.AUTO,
) {
    companion object {
        const val AUDIO_DELAY_MIN_MS = -2000
        const val AUDIO_DELAY_MAX_MS = 2000
    }

    fun withAudioDelay(delayMs: Int): PlayerSettings =
        copy(audioDelayMs = delayMs.coerceIn(AUDIO_DELAY_MIN_MS, AUDIO_DELAY_MAX_MS))
}
