package com.c0replayer.core.common.time

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Locale-abhängige Datums-/Zeitformate (statt fest verdrahteter Muster oder `Locale.GERMANY`).
 * Die Formatter sind unveränderlich und threadsicher – in Composables mit `remember(locale)` cachen.
 */
object LocalizedTimeFormat {
    /** Uhrzeit, z. B. "20:15" (de) bzw. "8:15 PM" (en-US). */
    fun time(locale: Locale, style: FormatStyle = FormatStyle.SHORT, zone: ZoneId = ZoneId.systemDefault()): DateTimeFormatter =
        DateTimeFormatter.ofLocalizedTime(style).withLocale(locale).withZone(zone)

    /** Datum mit Uhrzeit, z. B. "29.11.2026, 20:15". */
    fun dateTime(
        locale: Locale,
        dateStyle: FormatStyle = FormatStyle.MEDIUM,
        timeStyle: FormatStyle = FormatStyle.SHORT,
        zone: ZoneId = ZoneId.systemDefault(),
    ): DateTimeFormatter = DateTimeFormatter.ofLocalizedDateTime(dateStyle, timeStyle).withLocale(locale).withZone(zone)

    /** Formatiert einen Epoch-Millisekunden-Zeitstempel mit [formatter]. */
    fun format(formatter: DateTimeFormatter, epochMs: Long): String = formatter.format(Instant.ofEpochMilli(epochMs))
}
