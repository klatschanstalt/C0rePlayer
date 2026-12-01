package com.c0replayer.core.parsers.m3u

import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.parsers.io.StreamSupport
import com.c0replayer.core.parsers.io.CharsetDetector
import java.io.BufferedReader
import java.io.InputStream
import javax.inject.Inject

/**
 * Speicherschonender Streaming-Parser für M3U/M3U8-Playlists (auch >100.000 Zeilen).
 *
 * Die Datei wird zeilenweise über [BufferedReader.useLines] gelesen; es liegt immer nur der aktuelle
 * Eintrag im Speicher. Die Einträge werden als lazy [Sequence] an [parse] übergeben und müssen innerhalb
 * des Blocks konsumiert werden (z. B. direkt in 1.000er-Batches in Room schreiben).
 */
class M3uParser @Inject constructor() {

    /**
     * @param block erhält den Playlist-Header und die lazy Sequenz aller Einträge. Inline, damit im Block
     * suspendierende Datenbank-Schreibvorgänge möglich sind.
     */
    inline fun <R> parse(input: InputStream, stats: M3uParseStats? = null, block: (M3uHeader, Sequence<M3uEntry>) -> R): R {
        val reader = CharsetDetector.openReader(StreamSupport.maybeGunzip(input))
        return reader.useLines { lines -> parseLines(lines, stats, block) }
    }

    inline fun <R> parseLines(lines: Sequence<String>, stats: M3uParseStats? = null, block: (M3uHeader, Sequence<M3uEntry>) -> R): R {
        val iterator = lines.iterator()
        var header = M3uHeader()
        var firstLine: String? = null
        while (iterator.hasNext()) {
            val line = iterator.next().trim().removePrefix(BOM)
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTM3U", ignoreCase = true)) header = parseHeader(line) else firstLine = line
            break
        }
        val remaining = sequence {
            firstLine?.let { yield(it) }
            while (iterator.hasNext()) yield(iterator.next())
        }
        return block(header, entries(remaining, header, stats))
    }

    fun entries(lines: Sequence<String>, header: M3uHeader, stats: M3uParseStats? = null): Sequence<M3uEntry> = sequence {
        var pending: PendingEntry? = null
        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    if (pending != null) stats?.skipped++ // EXTINF ohne URL
                    pending = parseExtInf(line)
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> pending?.let {
                    if (it.group == null) it.group = line.substringAfter(':').trim().ifEmpty { null }
                }
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> pending?.applyOption(line.substringAfter(':'))
                line.startsWith("#KODIPROP:", ignoreCase = true) -> pending?.applyOption(line.substringAfter(':'))
                line.startsWith("#") -> Unit // Kommentare / unbekannte Direktiven
                else -> {
                    val entry = pending
                    pending = null
                    if (entry != null) {
                        if (isPlayableUrl(line)) yield(entry.toEntry(line, header)) else stats?.let { it.failed++ }
                    } else if (looksLikeUrl(line)) {
                        if (isPlayableUrl(line)) yield(PendingEntry(title = line.substringAfterLast('/')).toEntry(line, header)) else stats?.let { it.failed++ }
                    } else {
                        stats?.skipped++ // weder Metadaten noch URL
                    }
                }
            }
        }
    }

    fun parseHeader(line: String): M3uHeader {
        val attrs = parseAttributes(line, 0, line.length)
        val epg = (attrs["url-tvg"] ?: attrs["x-tvg-url"] ?: attrs["tvg-url"])
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        return M3uHeader(
            epgUrls = epg,
            catchup = attrs["catchup"],
            catchupDays = attrs["catchup-days"]?.toIntOrNull(),
            catchupSource = attrs["catchup-source"],
            userAgent = attrs["user-agent"] ?: attrs["http-user-agent"],
            declared = true,
        )
    }

    private fun parseExtInf(line: String): PendingEntry {
        val colon = line.indexOf(':')
        val titleComma = findTitleComma(line, if (colon < 0) 0 else colon + 1)
        val metaEnd = if (titleComma < 0) line.length else titleComma
        val title = if (titleComma < 0) "" else line.substring(titleComma + 1).trim()

        val metaStart = if (colon < 0) line.length else colon + 1
        var durationEnd = metaStart
        while (durationEnd < metaEnd && line[durationEnd] != ' ' && line[durationEnd] != '\t') durationEnd++
        val duration = line.substring(metaStart.coerceAtMost(durationEnd), durationEnd).trim().toDoubleOrNull()?.toLong() ?: -1L

        val attrs = parseAttributes(line, durationEnd, metaEnd)
        return PendingEntry(
            title = title.ifEmpty { attrs["tvg-name"].orEmpty() },
            duration = duration,
            tvgId = attrs["tvg-id"]?.ifBlank { null },
            tvgName = attrs["tvg-name"]?.ifBlank { null },
            tvgLogo = (attrs["tvg-logo"] ?: attrs["logo"])?.ifBlank { null },
            group = attrs["group-title"]?.ifBlank { null },
            channelNumber = (attrs["tvg-chno"] ?: attrs["channel-number"])?.toIntOrNull(),
            catchup = attrs["catchup"] ?: attrs["catchup-type"],
            catchupDays = attrs["catchup-days"]?.toIntOrNull(),
            catchupSource = attrs["catchup-source"]?.ifBlank { null },
            timeshift = (attrs["timeshift"] ?: attrs["tvg-rec"])?.toIntOrNull(),
            userAgent = attrs["user-agent"] ?: attrs["http-user-agent"],
            referrer = attrs["referrer"] ?: attrs["http-referrer"],
        )
    }

    /** Erstes Komma außerhalb von Anführungszeichen trennt Attribute vom Titel. */
    private fun findTitleComma(line: String, from: Int): Int {
        var inQuotes = false
        for (i in from until line.length) {
            when (line[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return i
            }
        }
        return -1
    }

    /** Liest `key="value"` und `key=value` Paare ohne Regex (schnell bei sehr großen Playlists). */
    fun parseAttributes(line: String, start: Int, end: Int): Map<String, String> {
        val result = HashMap<String, String>(8)
        var i = start
        while (i < end) {
            while (i < end && (line[i] == ' ' || line[i] == '\t')) i++
            val keyStart = i
            while (i < end && line[i] != '=' && line[i] != ' ' && line[i] != '\t') i++
            if (i >= end || line[i] != '=') continue
            val key = line.substring(keyStart, i).lowercase()
            i++ // '='
            val value: String
            if (i < end && line[i] == '"') {
                val close = line.indexOf('"', i + 1).let { if (it < 0 || it > end) end else it }
                value = line.substring(i + 1, close)
                i = close + 1
            } else {
                val valueStart = i
                while (i < end && line[i] != ' ' && line[i] != '\t') i++
                value = line.substring(valueStart, i)
            }
            if (key.isNotEmpty() && key.first() != '#') result[key] = value.trim()
        }
        return result
    }

    class PendingEntry(
        val title: String,
        val duration: Long = -1,
        val tvgId: String? = null,
        val tvgName: String? = null,
        val tvgLogo: String? = null,
        var group: String? = null,
        val channelNumber: Int? = null,
        val catchup: String? = null,
        val catchupDays: Int? = null,
        val catchupSource: String? = null,
        val timeshift: Int? = null,
        var userAgent: String? = null,
        var referrer: String? = null,
    ) {
        fun applyOption(option: String) {
            val key = option.substringBefore('=').trim().lowercase()
            val value = option.substringAfter('=', "").trim()
            when (key) {
                "http-user-agent", "user-agent" -> userAgent = value
                "http-referrer", "http-referer", "referrer" -> referrer = value
            }
        }

        fun toEntry(url: String, header: M3uHeader) = M3uEntry(
            title = title.ifEmpty { tvgName ?: url.substringAfterLast('/') },
            url = url,
            durationSec = duration,
            tvgId = tvgId,
            tvgName = tvgName,
            tvgLogo = tvgLogo,
            groupTitle = group,
            channelNumber = channelNumber,
            catchup = catchup ?: header.catchup,
            catchupDays = catchupDays ?: header.catchupDays,
            catchupSource = catchupSource ?: header.catchupSource,
            timeshiftHours = timeshift,
            userAgent = userAgent ?: header.userAgent,
            referrer = referrer,
            kind = guessKind(url),
        )
    }

    companion object {
        const val BOM = "﻿"
        private val VOD_EXTENSIONS = setOf("mp4", "mkv", "avi", "mov", "webm", "m4v", "wmv", "flv", "mpg", "mpeg")

        fun looksLikeUrl(line: String): Boolean = line.contains("://")

        /**
         * Syntaktisch gültiges Schema (RFC 3986: Buchstabe, dann Buchstaben/Ziffern/+.-) mit nicht leerem Rest.
         * Bewusst keine Schema-Whitelist: rtmp, rtsps, srt u. a. wurden bisher importiert und bleiben erhalten.
         * Lokale/aktive Schemata aus fremden Playlists werden abgewiesen (Zugriff auf Gerätedateien).
         */
        private val BLOCKED_SCHEMES = setOf("file", "content", "data", "javascript", "android.resource")

        fun isPlayableUrl(url: String): Boolean {
            val idx = url.indexOf("://")
            if (idx <= 0 || idx + 3 >= url.length) return false
            if (!url[0].isLetter()) return false
            for (i in 1 until idx) {
                val c = url[i]
                if (!(c.isLetterOrDigit() || c == '+' || c == '.' || c == '-')) return false
            }
            return url.substring(0, idx).lowercase() !in BLOCKED_SCHEMES
        }

        fun guessKind(url: String): ContentKind {
            val path = url.substringBefore('?').lowercase()
            return when {
                "/series/" in path -> ContentKind.SERIES
                "/movie/" in path || "/movies/" in path -> ContentKind.MOVIE
                path.substringAfterLast('.', "") in VOD_EXTENSIONS -> ContentKind.MOVIE
                else -> ContentKind.LIVE
            }
        }
    }
}
