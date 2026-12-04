package com.c0replayer.desktop.app

import androidx.compose.ui.graphics.Color
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Systemakzentfarbe des Desktops (Gegenstueck zu „Dynamische Farben“ auf Android): Windows (DWM-Akzent),
 * GNOME 47+ (`accent-color`) und KDE (`kdeglobals`). Liefert `null`, wenn nichts erkannt wird (Markenfarben bleiben).
 * Ergebnis wird einmal pro Prozess ermittelt; Prozessaufrufe haben ein Zeitlimit von 2 s.
 */
object SystemAccent {
    val color: Color? by lazy { runCatching { detect() }.getOrNull() }

    private fun detect(): Color? {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        return if (os.contains("win")) {
            runCommand(listOf("reg", "query", "HKCU\\Software\\Microsoft\\Windows\\DWM", "/v", "AccentColor"))?.let(::parseWindowsAccent)
        } else {
            runCommand(listOf("gsettings", "get", "org.gnome.desktop.interface", "accent-color"))?.let(::parseGnomeAccent)
                ?: kdeAccent()
        }
    }

    private fun kdeAccent(): Color? {
        val home = System.getProperty("user.home") ?: return null
        val file = File(home, ".config/kdeglobals").takeIf { it.isFile } ?: return null
        return parseKdeAccent(file.readText())
    }

    internal fun runCommand(cmd: List<String>, timeoutSec: Long = 2): String? = runProcess(cmd, timeoutSec)

    /** `reg query`-Ausgabe: `AccentColor REG_DWORD 0xAABBGGRR`. */
    internal fun parseWindowsAccent(output: String): Color? {
        val hex = Regex("""AccentColor\s+REG_DWORD\s+0x([0-9a-fA-F]{1,8})""").find(output)?.groupValues?.get(1) ?: return null
        val v = hex.toLong(16)
        return Color(red = (v and 0xFF).toInt(), green = ((v shr 8) and 0xFF).toInt(), blue = ((v shr 16) and 0xFF).toInt())
    }

    /** `gsettings get`-Ausgabe, z. B. `'blue'`. */
    internal fun parseGnomeAccent(output: String): Color? = when (output.trim().trim('\'', '"').lowercase()) {
        "blue" -> Color(0xFF3584E4)
        "teal" -> Color(0xFF2190A4)
        "green" -> Color(0xFF3A944A)
        "yellow" -> Color(0xFFC88800)
        "orange" -> Color(0xFFED5B00)
        "red" -> Color(0xFFE62D42)
        "pink" -> Color(0xFFD56199)
        "purple" -> Color(0xFF9141AC)
        "slate" -> Color(0xFF6F8396)
        else -> null
    }

    /** `kdeglobals`: Abschnitt `[General]`, Zeile `AccentColor=r,g,b`. */
    internal fun parseKdeAccent(text: String): Color? {
        var inGeneral = false
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("[")) {
                inGeneral = line == "[General]"
                continue
            }
            if (!inGeneral || !line.startsWith("AccentColor=")) continue
            val parts = line.substringAfter('=').split(',').mapNotNull { it.trim().toIntOrNull() }
            if (parts.size >= 3 && parts.take(3).all { it in 0..255 }) return Color(parts[0], parts[1], parts[2])
        }
        return null
    }
}

/** Fuehrt einen Befehl mit Zeitlimit aus und liefert stdout (nur bei Exitcode 0), sonst `null`. */
internal fun runProcess(cmd: List<String>, timeoutSec: Long): String? = try {
    val p = ProcessBuilder(cmd).redirectErrorStream(false).redirectError(ProcessBuilder.Redirect.DISCARD).start()
    p.outputStream.close()
    val out = StringBuilder()
    val reader = Thread { runCatching { out.append(p.inputStream.bufferedReader().readText()) } }.apply { isDaemon = true; start() }
    if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) {
        p.destroyForcibly()
        null
    } else {
        reader.join(500)
        if (p.exitValue() == 0) out.toString() else null
    }
} catch (_: Exception) {
    null
}
