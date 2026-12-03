package com.c0replayer.desktop

import java.util.Locale

/** Texte der Desktop-Vorschau (DE/EN nach Systemsprache). Später: Compose Resources gemeinsam mit Android. */
data class Strings(
    val windowTitle: String,
    val urlPlaceholder: String,
    val play: String,
    val modeSoftware: String,
    val modeNative: String,
    val invalidInput: String,
    val libMissing: String,
    val audio: String,
    val subtitles: String,
    val fullscreen: String,
    val exitFullscreen: String,
    val emptyHint: String,
    val shortcuts: String,
    val frames: String,
) {
    companion object {
        private val DE = Strings(
            windowTitle = "C0rePlayer – Windows-Vorschau",
            urlPlaceholder = "Stream-URL oder Dateipfad",
            play = "Abspielen",
            modeSoftware = "Software",
            modeNative = "Nativ (GPU)",
            invalidInput = "Bitte eine gültige Stream-URL (http, https, rtsp, udp …) oder eine vorhandene Datei angeben.",
            libMissing = "libmpv wurde nicht gefunden. Bitte die App neu installieren.",
            audio = "Ton",
            subtitles = "Untertitel",
            fullscreen = "Vollbild",
            exitFullscreen = "Vollbild beenden",
            emptyHint = "URL eingeben und „Abspielen“ wählen",
            shortcuts = "Leertaste Pause · ←/→ 10 s · ↑/↓ Lautstärke · F Vollbild · A Ton · S Untertitel",
            frames = "Frames (gezeigt/verworfen)",
        )
        private val EN = Strings(
            windowTitle = "C0rePlayer – Windows preview",
            urlPlaceholder = "Stream URL or file path",
            play = "Play",
            modeSoftware = "Software",
            modeNative = "Native (GPU)",
            invalidInput = "Please enter a valid stream URL (http, https, rtsp, udp …) or an existing file.",
            libMissing = "libmpv was not found. Please reinstall the app.",
            audio = "Audio",
            subtitles = "Subtitles",
            fullscreen = "Full screen",
            exitFullscreen = "Exit full screen",
            emptyHint = "Enter a URL and choose “Play”",
            shortcuts = "Space pause · ←/→ 10 s · ↑/↓ volume · F full screen · A audio · S subtitles",
            frames = "Frames (shown/dropped)",
        )

        fun forLocale(locale: Locale = Locale.getDefault()): Strings = if (locale.language == "de") DE else EN
    }
}
