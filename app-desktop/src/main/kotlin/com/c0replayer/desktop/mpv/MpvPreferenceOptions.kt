package com.c0replayer.desktop.mpv

import com.c0replayer.core.model.DecoderMode
import com.c0replayer.core.model.FrameRateMode
import com.c0replayer.core.model.PlayerSettings
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

/**
 * Bruecke von den gemeinsamen Player-Einstellungen zu mpv-Optionen (Name -> Wert, als `mpv_set_option_string`).
 * Aufruf: nach `mpv_create` und vor `mpv_initialize` (hwdec, Cache) bzw. jederzeit per `mpv_set_property_string`
 * (Sprachen, Untertitelstil, sid). Nicht gesetzte Sprachen werden weggelassen (mpv-Standard bleibt).
 */
fun PlayerSettings.toMpvOptions(): Map<String, String> = buildMap {
    preferredAudioLanguage?.takeIf { it.isNotBlank() }?.let { put("alang", it.trim()) }
    preferredSubtitleLanguage?.takeIf { it.isNotBlank() }?.let { put("slang", it.trim()) }
    put("sid", if (subtitlesEnabled) "auto" else "no")
    put("sub-scale", String.format(Locale.ROOT, "%.2f", subtitleStyle.textSizeScale.coerceIn(0.3f, 3f)))
    put("sub-back-color", mpvColor(subtitleStyle.backgroundColor))
    put("sub-border-size", if (subtitleStyle.edgeOutline) "3" else "0")
    // Tunneling-Gegenstück: direkter Hardware-Pfad mit allen Decodern statt geprüfter Auswahl (Standard bleibt *-safe).
    put(
        "hwdec",
        when (decoderMode) {
            DecoderMode.HARDWARE_PREFERRED -> if (tunneling) "auto" else "auto-safe"
            DecoderMode.HARDWARE_ONLY -> "auto"
            DecoderMode.SOFTWARE_PREFERRED -> "no"
        },
    )
    // Nachtmodus: Dynamikkompression (leise Dialoge lauter, laute Szenen leiser).
    if (nightMode) put("af", NIGHT_MODE_FILTER)
    // Bildrate anpassen: Desktop-Gegenstück = weiches Angleichen an die Bildschirmfrequenz.
    if (frameRateMode != FrameRateMode.OFF) {
        put("video-sync", "display-resample")
        put("interpolation", "yes")
    }
    // Audio-Verzögerung (ms -> s).
    put("audio-delay", String.format(Locale.ROOT, "%.3f", audioDelayMs / 1000.0))
    put("cache", "yes")
    put("cache-secs", (maxBufferMs / 1000).coerceAtLeast(1).toString())
    put("demuxer-readahead-secs", (minBufferMs / 1000).coerceAtLeast(1).toString())
    put("demuxer-max-bytes", "${DEMUXER_MAX_MIB}MiB")
}

/** 0xAARRGGBB -> mpv-Farbe `#AARRGGBB`. */
internal fun mpvColor(argb: Long): String = String.format(Locale.ROOT, "#%08X", argb and 0xFFFFFFFFL)

private const val DEMUXER_MAX_MIB = 150
internal const val NIGHT_MODE_FILTER = "acompressor=threshold=-20dB:ratio=4:makeup=6dB"

/**
 * Prozessweit gültige Nutzer-Einstellungen für neue Player (Hauptplayer, Miniplayer, Multi-View).
 * Die App aktualisiert sie aus den gespeicherten Einstellungen; Tests/Selbsttest nutzen die leeren Standardwerte.
 */
object MpvUserDefaults {
    /** Zusammengeführte Optionen (PlayerSettings + Desktop-Einstellungen, Reihenfolge siehe [DesktopPlaybackOptions]). */
    @Volatile var options: Map<String, String> = emptyMap()
    @Volatile var seekSeconds: Int = 10
    @Volatile var smartReconnect: Boolean = true
    @Volatile var maxReconnectAttempts: Int = 8

    @Volatile private var baseOptions: Map<String, String> = emptyMap()
    @Volatile var desktop: DesktopPlaybackOptions = DesktopPlaybackOptions()
        private set

    /** Zur Laufzeit setzbare Optionen (siehe [liveOptionsOf]); laufende Player wenden Änderungen sofort an. */
    val liveOptions = MutableStateFlow<Map<String, String>>(emptyMap())

    /** FFmpeg-Netzwerk-Reconnect (nur bei aktivem Smart-Reconnect). */
    const val NETWORK_RECONNECT_OPTIONS = "reconnect=1,reconnect_streamed=1,reconnect_on_network_error=1,reconnect_delay_max=8"

    fun update(settings: PlayerSettings) {
        baseOptions = settings.toMpvOptions()
        seekSeconds = (settings.seekIncrementMs / 1000).coerceIn(1, 600)
        smartReconnect = settings.smartReconnect
        maxReconnectAttempts = settings.maxReconnectAttempts.coerceIn(1, 50)
        recompute()
    }

    /** Übernimmt geänderte Desktop-Wiedergabe-Einstellungen (Audio, Bild, Untertitel, Profil). */
    fun updateDesktop(value: DesktopPlaybackOptions) {
        desktop = value
        recompute()
    }

    private fun recompute() {
        options = mergeMpvOptions(baseOptions, desktop)
        liveOptions.value = liveOptionsOf(options)
    }
}

/** Im Software-Modus müssen Hardware-Decoder ihre Bilder in den Hauptspeicher kopieren (-copy-Varianten). */
internal fun hwdecFor(mode: RenderMode, value: String): String =
    if (mode == RenderMode.Software && value != "no" && !value.endsWith("-copy") && !value.contains("-copy-")) {
        if (value.endsWith("-safe")) value.removeSuffix("-safe") + "-copy-safe" else "$value-copy"
    } else value
