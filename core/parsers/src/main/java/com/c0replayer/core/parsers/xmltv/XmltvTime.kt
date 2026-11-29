package com.c0replayer.core.parsers.xmltv

import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * Parser für XMLTV-Zeitstempel: `YYYYMMDDhhmmss +hhmm` (Sekunden, Zeitzone optional; ohne Zone = UTC).
 * Bewusst ohne DateTimeFormatter implementiert, da er bei Millionen Sendungen merklich Zeit kostet.
 */
object XmltvTime {
    fun parse(raw: String?): Long? {
        if (raw == null) return null
        val s = raw.trim()
        if (s.length < 12 || !s.substring(0, 12).all(Char::isDigit)) return null
        return try {
            val year = s.substring(0, 4).toInt()
            val month = s.substring(4, 6).toInt()
            val day = s.substring(6, 8).toInt()
            val hour = s.substring(8, 10).toInt()
            val minute = s.substring(10, 12).toInt()
            val second = if (s.length >= 14 && s[12].isDigit() && s[13].isDigit()) s.substring(12, 14).toInt() else 0
            val offsetSeconds = parseOffset(s.substring(if (s.length >= 14 && s[12].isDigit()) 14 else 12).trim())
            LocalDateTime.of(year, month, day, hour, minute, second).toEpochSecond(ZoneOffset.UTC) * 1000L - offsetSeconds * 1000L
        } catch (e: RuntimeException) {
            null
        }
    }

    private fun parseOffset(zone: String): Long {
        if (zone.isEmpty() || zone.equals("UTC", true) || zone.equals("GMT", true) || zone == "Z") return 0
        val sign = when (zone[0]) {
            '+' -> 1
            '-' -> -1
            else -> return 0
        }
        val digits = zone.substring(1).filter(Char::isDigit)
        if (digits.length < 2) return 0
        val hours = digits.substring(0, 2).toInt()
        val minutes = if (digits.length >= 4) digits.substring(2, 4).toInt() else 0
        return sign * (hours * 3600L + minutes * 60L)
    }
}
