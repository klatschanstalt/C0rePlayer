package com.c0replayer.core.parsers.catchup

import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.Channel
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale
import javax.inject.Inject

/**
 * Erzeugt Catch-up-/Timeshift-URLs für vergangene Sendungen.
 *
 * Unterstützt:
 * - **Xtream Codes**: `/timeshift/{user}/{pass}/{dauer_min}/{YYYY-MM-DD:HH-MM}/{streamId}.ts`
 * - **Flussonic**: HLS `.../index-{start}-{dauer}.m3u8`, MPEG-TS `.../timeshift_abs-{start}.ts`
 * - **Shift**: `?utc={start}&lutc={jetzt}` an die Stream-URL angehängt
 * - **Default / Append**: `catchup-source`-Vorlage mit Platzhaltern (`{utc}`, `${start}`, `{utcend}`, `${end}`,
 *   `{lutc}`, `${now}`, `${timestamp}`, `{duration}`, `{duration:60}`, `{offset:1}`, `{Y}{m}{d}{H}{M}{S}`,
 *   `{utc:YmdHMS}` (UTC), `${start:Y-m-d}` (lokal), `${start-format}` ...); bei Append wird die Vorlage an die Stream-URL angehängt.
 */
class CatchupUrlBuilder(private val zone: ZoneId) {

    @Inject
    constructor() : this(ZoneId.systemDefault())

    fun build(channel: Channel, startMs: Long, endMs: Long, nowMs: Long): String? {
        if (channel.catchupType == CatchupType.NONE) return null
        if (startMs >= nowMs) return null
        if (channel.catchupDays > 0 && nowMs - startMs > channel.catchupDays * DAY_MS + HOUR_MS) return null
        val end = endMs.coerceAtLeast(startMs + 60_000)
        return when (channel.catchupType) {
            CatchupType.NONE -> null
            CatchupType.XTREAM -> xtream(channel.streamUrl, startMs, end)
            CatchupType.FLUSSONIC -> flussonic(channel.streamUrl, startMs, end)
            CatchupType.SHIFT -> shift(channel.streamUrl, channel.catchupSource, startMs, end, nowMs)
            CatchupType.DEFAULT -> channel.catchupSource?.let { applyTemplate(it, startMs, end, nowMs) }
                ?: shift(channel.streamUrl, null, startMs, end, nowMs)
            CatchupType.APPEND -> channel.catchupSource?.let { channel.streamUrl + applyTemplate(it, startMs, end, nowMs) }
                ?: shift(channel.streamUrl, null, startMs, end, nowMs)
        }
    }

    /** `http://host:port/live/user/pass/123.ts` bzw. `http://host:port/user/pass/123` → Timeshift-URL. */
    fun xtream(streamUrl: String, startMs: Long, endMs: Long): String? {
        val match = XTREAM_LIVE.matchEntire(streamUrl) ?: return null
        val (base, user, pass, streamId) = match.destructured
        val minutes = ((endMs - startMs) / 60_000L).coerceAtLeast(1)
        val start = ZonedDateTime.ofInstant(Instant.ofEpochMilli(startMs), zone)
        val stamp = String.format(Locale.ROOT, "%04d-%02d-%02d:%02d-%02d", start.year, start.monthValue, start.dayOfMonth, start.hour, start.minute)
        return "$base/timeshift/$user/$pass/$minutes/$stamp/$streamId.ts"
    }

    fun flussonic(streamUrl: String, startMs: Long, endMs: Long): String? {
        val query = streamUrl.substringAfter('?', "").let { if (it.isEmpty()) "" else "?$it" }
        val path = streamUrl.substringBefore('?')
        val start = startMs / 1000
        val duration = (endMs - startMs) / 1000
        val lastSlash = path.lastIndexOf('/')
        if (lastSlash < 0) return null
        val dir = path.substring(0, lastSlash)
        val file = path.substring(lastSlash + 1)
        return when {
            file.endsWith(".m3u8") -> "$dir/${file.removeSuffix(".m3u8")}-$start-$duration.m3u8$query"
            file == "mpegts" || file.endsWith(".ts") -> "$dir/timeshift_abs-$start.ts$query"
            else -> "$path/timeshift_abs-$start.ts$query" // Kanal-URL ohne Dateiname
        }
    }

    fun shift(streamUrl: String, template: String?, startMs: Long, endMs: Long, nowMs: Long): String {
        if (!template.isNullOrBlank()) {
            val applied = applyTemplate(template, startMs, endMs, nowMs)
            return if (applied.contains("://")) applied else streamUrl + applied
        }
        val separator = if ('?' in streamUrl) '&' else '?'
        return "$streamUrl${separator}utc=${startMs / 1000}&lutc=${nowMs / 1000}"
    }

    fun applyTemplate(template: String, startMs: Long, endMs: Long, nowMs: Long): String {
        val startSec = startMs / 1000
        val endSec = endMs / 1000
        val nowSec = nowMs / 1000
        val durationSec = endSec - startSec
        val start = ZonedDateTime.ofInstant(Instant.ofEpochMilli(startMs), zone)
        val startUtc = ZonedDateTime.ofInstant(Instant.ofEpochMilli(startMs), ZoneOffset.UTC)
        val end = ZonedDateTime.ofInstant(Instant.ofEpochMilli(endMs), zone)
        val endUtc = ZonedDateTime.ofInstant(Instant.ofEpochMilli(endMs), ZoneOffset.UTC)

        return PLACEHOLDER.replace(template) { match ->
            val name = match.groupValues[1]
            val arg = match.groupValues[2].ifEmpty { null }
            when (name) {
                "utc" -> arg?.let { formatDate(startUtc, it) } ?: startSec.toString()
                "start" -> arg?.let { formatDate(start, it) } ?: startSec.toString()
                "utcend" -> arg?.let { formatDate(endUtc, it) } ?: endSec.toString()
                "end" -> arg?.let { formatDate(end, it) } ?: endSec.toString()
                "lutc", "now", "timestamp" -> nowSec.toString()
                "duration" -> (durationSec / (arg?.toLongOrNull()?.coerceAtLeast(1) ?: 1)).toString()
                "offset" -> ((nowSec - startSec) / (arg?.toLongOrNull()?.coerceAtLeast(1) ?: 1)).toString()
                "start-format" -> formatDate(start, arg ?: "Y-m-d:H-M")
                "end-format" -> formatDate(end, arg ?: "Y-m-d:H-M")
                "Y" -> pad(start.year, 4)
                "m" -> pad(start.monthValue)
                "d" -> pad(start.dayOfMonth)
                "H" -> pad(start.hour)
                "M" -> pad(start.minute)
                "S" -> pad(start.second)
                else -> match.value
            }
        }
    }

    /** Formatbuchstaben wie in Kodi/pvr.iptvsimple: Y m d H M S; andere Zeichen bleiben erhalten. */
    private fun formatDate(time: ZonedDateTime, pattern: String): String = buildString {
        for (ch in pattern) {
            append(
                when (ch) {
                    'Y' -> pad(time.year, 4)
                    'm' -> pad(time.monthValue)
                    'd' -> pad(time.dayOfMonth)
                    'H' -> pad(time.hour)
                    'M' -> pad(time.minute)
                    'S' -> pad(time.second)
                    else -> ch.toString()
                },
            )
        }
    }

    private fun pad(value: Int, width: Int = 2) = value.toString().padStart(width, '0')

    private companion object {
        const val HOUR_MS = 3_600_000L
        const val DAY_MS = 24 * HOUR_MS
        val XTREAM_LIVE = Regex("""^(https?://[^/]+)(?:/live)?/([^/]+)/([^/]+)/(\d+)(?:\.\w+)?$""")
        // Android nutzt ICU-Regex: Anders als auf der JVM muss auch die schließende `}` maskiert sein,
        // sonst wirft bereits die Klasseninitialisierung eine PatternSyntaxException.
        val PLACEHOLDER = Regex("""\$?\{([A-Za-z-]+)(?::([^}]*))?\}""")
    }
}
