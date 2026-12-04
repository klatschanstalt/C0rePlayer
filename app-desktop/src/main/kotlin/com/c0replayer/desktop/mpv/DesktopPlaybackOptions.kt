package com.c0replayer.desktop.mpv

import java.util.Locale

/** Qualitätsprofil: eine feste Menge mpv-Optionen (siehe [DesktopPlaybackOptions.profileOptions]). */
enum class QualityProfile { AUTO, MAX_QUALITY, CINEMA, LIVE_SPORT, POWER_SAVING, COMPATIBILITY }

/** Lautstärke-Normalisierung über ein Lavfi-Filter im `af`. */
enum class LoudnessNormalization { OFF, DYNAUDNORM, LOUDNORM }

/** Kanal-Layout der Ausgabe (`audio-channels`); [AUTO] lässt mpv entscheiden. */
enum class ChannelLayout(val mpvValue: String?) { AUTO(null), STEREO("stereo"), SURROUND_5_1("5.1"), SURROUND_7_1("7.1") }

/** Deinterlacing: [AUTO] = mpv-Standard unverändert, sonst `deinterlace=yes|no`. */
enum class DeinterlaceMode { AUTO, ON, OFF }

/** Tone-Mapping-Kurve für HDR → SDR (`tone-mapping`); [AUTO] = mpv-Standard. */
enum class ToneMappingMode(val mpvValue: String?) { AUTO(null), BT2390("bt.2390"), HABLE("hable"), MOBIUS("mobius") }

/** Codecs, die per `audio-spdif` durchgereicht werden können. */
val PASSTHROUGH_CODECS: List<String> = listOf("ac3", "eac3", "dts", "dts-hd", "truehd")

/**
 * Desktop-eigene Wiedergabe-Einstellungen für Audio, Bild und Untertitel (gespeichert in `desktop.properties`,
 * nicht in den gemeinsamen Android-`PlayerSettings`). Alle Standardwerte erzeugen keine zusätzliche mpv-Option.
 *
 * **Reihenfolge der Optionen** (spätere gewinnen, siehe [mergeMpvOptions]):
 * 1. Aus `PlayerSettings` abgeleitete Optionen (`toMpvOptions`: Decoder, Puffer, Nachtmodus, Bildrate, Untertitelstil).
 * 2. Optionen des Qualitätsprofils. Ausnahmen, bei denen Schritt 1 gewinnt, weil dort explizit gewählt:
 *    `hwdec=no` (Software-Decoder gewählt). Ein gewähltes Profil (nicht Auto) ist eine bewusste Entscheidung und setzt
 *    `video-sync`/`interpolation` auch dann, wenn „Bildrate anpassen“ (Standard: nahtlos) aktiv ist.
 * 3. Explizit gesetzte Desktop-Optionen (alles, was nicht auf Auto/Aus/Standard steht): Audio-Gerät, Passthrough,
 *    exklusiver Modus, `af` (mit dem Nachtmodus kombiniert statt überschrieben), Kanal-Layout, Deinterlacing,
 *    Tone-Mapping, HDR-Hinweis, Untertitel-Position/-Farbe/-Kodierung/forced.
 * Das Profil [QualityProfile.AUTO] setzt nichts.
 */
data class DesktopPlaybackOptions(
    val profile: QualityProfile = QualityProfile.AUTO,
    /** mpv-Gerätename aus `audio-device-list` (z. B. `auto`). */
    val audioDevice: String = "auto",
    /** Codecs für S/PDIF-Passthrough (nur mit AVR/HDMI-Empfänger sinnvoll). */
    val passthrough: Set<String> = emptySet(),
    /** WASAPI-Exklusivmodus (nur Windows). */
    val exclusiveMode: Boolean = false,
    val normalization: LoudnessNormalization = LoudnessNormalization.OFF,
    /**
     * Dialog-Verstärkung: Anhebung des Sprachbands (Peak-EQ, 2,5 kHz, +4 dB) auf allen Kanälen. Ein Center-`pan`
     * wäre nur für ein festes Kanal-Layout korrekt und würde bei Stereo-/Mono-Material brechen; der EQ ist
     * layoutunabhängig.
     */
    val dialogBoost: Boolean = false,
    val channels: ChannelLayout = ChannelLayout.AUTO,
    val deinterlace: DeinterlaceMode = DeinterlaceMode.AUTO,
    val toneMapping: ToneMappingMode = ToneMappingMode.AUTO,
    /** `target-colorspace-hint=yes`: HDR-Metadaten an die Ausgabe melden (hardwareabhängig, nicht verifiziert). */
    val hdrOutputHint: Boolean = false,
    /** Untertitelposition in Prozent (`sub-pos`, 0 = oben, 100 = unten). */
    val subtitlePosition: Int = 100,
    /** Untertitelfarbe als `#RRGGBB` (`null` = mpv-Standard). */
    val subtitleColor: String? = null,
    /** `sub-codepage`; `null`/leer = mpv-Standard (UTF-8 mit Erkennung). */
    val subtitleCodepage: String? = null,
    /** Nur erzwungene Untertitel-Ereignisse zeigen (`sub-forced-events-only`). */
    val subtitleForcedOnly: Boolean = false,
) {
    /** Optionsmenge des gewählten Profils (Schritt 2 der Reihenfolge). */
    fun profileOptions(): Map<String, String> = when (profile) {
        QualityProfile.AUTO -> emptyMap()
        QualityProfile.MAX_QUALITY -> mapOf(
            "scale" to "ewa_lanczossharp", "cscale" to "ewa_lanczossharp", "dscale" to "mitchell",
            "correct-downscaling" to "yes", "deband" to "yes",
            "video-sync" to "display-resample", "interpolation" to "yes",
        )
        QualityProfile.CINEMA -> mapOf(
            "scale" to "spline36", "cscale" to "spline36", "dscale" to "mitchell", "deband" to "no",
            "video-sync" to "display-resample", "interpolation" to "no",
        )
        QualityProfile.LIVE_SPORT -> mapOf(
            "video-sync" to "audio", "interpolation" to "no",
            "cache-secs" to "6", "demuxer-readahead-secs" to "3", "demuxer-lavf-analyzeduration" to "1",
        )
        QualityProfile.POWER_SAVING -> mapOf(
            "hwdec" to "auto-safe", "interpolation" to "no", "video-sync" to "audio", "deband" to "no",
            "scale" to "bilinear", "cscale" to "bilinear", "dscale" to "bilinear",
        )
        QualityProfile.COMPATIBILITY -> mapOf(
            "hwdec" to "no", "vo" to "gpu", "interpolation" to "no", "video-sync" to "audio", "deband" to "no",
            "scale" to "bilinear", "cscale" to "bilinear", "dscale" to "bilinear",
        )
    }

    /** Explizit gesetzte Optionen ohne `af` (Schritt 3); `af` wird in [mergeMpvOptions] kombiniert. */
    fun explicitOptions(windows: Boolean = isWindows()): Map<String, String> = buildMap {
        if (audioDevice.isNotBlank() && audioDevice != "auto") put("audio-device", audioDevice)
        val codecs = PASSTHROUGH_CODECS.filter { it in passthrough }
        if (codecs.isNotEmpty()) put("audio-spdif", codecs.joinToString(","))
        if (exclusiveMode && windows) put("audio-exclusive", "yes")
        channels.mpvValue?.let { put("audio-channels", it) }
        when (deinterlace) {
            DeinterlaceMode.AUTO -> Unit
            DeinterlaceMode.ON -> put("deinterlace", "yes")
            DeinterlaceMode.OFF -> put("deinterlace", "no")
        }
        toneMapping.mpvValue?.let { put("tone-mapping", it) }
        if (hdrOutputHint) put("target-colorspace-hint", "yes")
        if (subtitlePosition != DEFAULT_SUB_POS) put("sub-pos", subtitlePosition.coerceIn(0, 150).toString())
        subtitleColor?.takeIf { HEX_COLOR.matches(it) }?.let { put("sub-color", it.uppercase(Locale.ROOT)) }
        subtitleCodepage?.takeIf { it.isNotBlank() && it != "auto" }?.let { put("sub-codepage", it) }
        if (subtitleForcedOnly) put("sub-forced-events-only", "yes")
    }

    /** `af`-Anteile dieser Einstellungen (Dialog-Verstärkung vor Normalisierung). */
    fun audioFilters(): List<String> = buildList {
        if (dialogBoost) add(DIALOG_BOOST_FILTER)
        when (normalization) {
            LoudnessNormalization.OFF -> Unit
            LoudnessNormalization.DYNAUDNORM -> add(DYNAUDNORM_FILTER)
            LoudnessNormalization.LOUDNORM -> add(LOUDNORM_FILTER)
        }
    }

    companion object {
        const val DEFAULT_SUB_POS = 100
        const val DIALOG_BOOST_FILTER = "lavfi=[equalizer=f=2500:width_type=q:w=0.8:g=4]"
        const val DYNAUDNORM_FILTER = "lavfi=[dynaudnorm=f=250:g=15]"
        const val LOUDNORM_FILTER = "lavfi=[loudnorm=I=-16:TP=-1.5:LRA=11]"
        private val HEX_COLOR = Regex("#[0-9a-fA-F]{6}")
    }
}

fun isWindows(): Boolean = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT).startsWith("windows")

/** Fügt `af`-Filter zu einer mpv-Liste zusammen (Komma-getrennt, Leere entfallen); `null`, wenn nichts übrig bleibt. */
fun combineAudioFilters(vararg filters: String?): String? =
    filters.filterNotNull().map(String::trim).filter(String::isNotEmpty).joinToString(",").ifEmpty { null }

/** Schlüssel, die auch bei laufender Wiedergabe per `set_property` gesetzt werden (nicht `hwdec`/`vo`). */
val LIVE_OPTION_DEFAULTS: Map<String, String> = linkedMapOf(
    "af" to "", "audio-device" to "auto", "audio-spdif" to "", "audio-exclusive" to "no", "audio-channels" to "auto-safe",
    "deinterlace" to "no", "tone-mapping" to "auto", "target-colorspace-hint" to "no",
    "sub-pos" to "100", "sub-color" to "#FFFFFF", "sub-codepage" to "auto", "sub-forced-events-only" to "no",
    "scale" to "lanczos", "cscale" to "lanczos", "dscale" to "hermite", "correct-downscaling" to "yes", "deband" to "no",
    "video-sync" to "audio", "interpolation" to "no", "cache-secs" to "50", "demuxer-readahead-secs" to "15",
)

/** Teilmenge von [options] für laufende Player; fehlende Schlüssel erhalten den mpv-Standard (Zurücksetzen). */
fun liveOptionsOf(options: Map<String, String>): Map<String, String> =
    LIVE_OPTION_DEFAULTS.mapValues { (key, default) -> options[key] ?: default }

/**
 * Führt die Optionen gemäß der Reihenfolge aus [DesktopPlaybackOptions] zusammen. [base] sind die aus `PlayerSettings`
 * abgeleiteten Optionen; der `af`-Wert von [base] (Nachtmodus) bleibt erhalten und wird mit den Desktop-Filtern
 * kombiniert (Reihenfolge: Dialog-Verstärkung, Normalisierung, Nachtmodus-Kompressor).
 */
fun mergeMpvOptions(
    base: Map<String, String>,
    desktop: DesktopPlaybackOptions,
    windows: Boolean = isWindows(),
): Map<String, String> {
    val result = LinkedHashMap(base)
    desktop.profileOptions().forEach { (key, value) ->
        val explicitInBase = when (key) {
            "hwdec" -> base["hwdec"] == "no"
            else -> false
        }
        if (!explicitInBase) result[key] = value
    }
    result.putAll(desktop.explicitOptions(windows))
    combineAudioFilters(*desktop.audioFilters().toTypedArray(), base["af"])?.let { result["af"] = it }
    return result
}
