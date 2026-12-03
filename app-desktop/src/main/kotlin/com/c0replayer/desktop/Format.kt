package com.c0replayer.desktop

import java.io.File
import java.util.Locale

/** `3725.4` → `1:02:05`, `65.0` → `1:05`; negative/ungültige Werte → `0:00`. */
fun formatTime(seconds: Double): String {
    val total = if (seconds.isFinite() && seconds > 0) seconds.toLong() else 0L
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%d:%02d", m, s)
}

/**
 * Prüft eine Benutzereingabe als abspielbare Quelle: unterstützte Netzwerkschemata oder eine vorhandene lokale
 * Datei (auch als `file:`-URI). Gibt die an libmpv zu übergebende Zeichenkette zurück oder `null`.
 */
fun normalizeMediaInput(raw: String, fileExists: (String) -> Boolean = { File(it).isFile }): String? {
    val input = raw.trim().trim('"')
    if (input.isEmpty()) return null
    val scheme = input.substringBefore("://", missingDelimiterValue = "").lowercase(Locale.ROOT)
    if (scheme.isNotEmpty()) {
        return when {
            scheme in NETWORK_SCHEMES -> input.takeIf { it.length > scheme.length + 3 }
            scheme == "file" -> input
            else -> null
        }
    }
    return input.takeIf(fileExists)
}

private val NETWORK_SCHEMES = setOf("http", "https", "rtsp", "rtmp", "rtmps", "udp", "rtp", "srt", "mms")
