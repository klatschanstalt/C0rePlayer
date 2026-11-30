package com.c0replayer.core.player.engine

import androidx.media3.common.util.UnstableApi
import androidx.media3.common.MimeTypes

/**
 * Ermittelt den Container-/Manifest-Typ eines Streams ohne Netzwerkzugriff.
 *
 * ExoPlayer erkennt HLS/DASH nur an der Dateiendung. IPTV-URLs haben aber oft keine (Xtream-Live
 * `…/live/user/pass/123`), tragen den Typ im Query (`?extension=m3u8`, `output=ts`) oder nutzen
 * `udp://`/`rtp://`/`rtsp://`. Reihenfolge: expliziter MIME-Typ → Schema → Query-Hinweis → Endung →
 * Xtream-Muster. `null` heißt „unbekannt“ – dann entscheidet ein Content-Type-Abruf oder ExoPlayer selbst.
 */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
object StreamMimeResolver {

    fun resolve(url: String, explicitMimeType: String? = null, isLive: Boolean = false): String? {
        fromContentType(explicitMimeType)?.let { return it }
        val trimmed = url.trim()
        when (schemeOf(trimmed)) {
            "rtsp", "rtsps" -> return MimeTypes.APPLICATION_RTSP
            "udp", "rtp" -> return MimeTypes.VIDEO_MP2T
        }
        val query = trimmed.substringBefore('#').substringAfter('?', missingDelimiterValue = "")
        queryHint(query)?.let { return it }
        val path = pathOf(trimmed)
        fromExtension(path.substringAfterLast('/').substringAfterLast('.', missingDelimiterValue = ""))?.let { return it }
        return if (isXtreamTsPath(path, isLive)) MimeTypes.VIDEO_MP2T else null
    }

    /** Wandelt einen HTTP-`Content-Type` (inkl. Parametern und Varianten) in einen Media3-MIME-Typ um. */
    fun fromContentType(contentType: String?): String? {
        val type = contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        if (type.isEmpty()) return null
        return when (type) {
            "application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/mpegurl", "audio/x-mpegurl",
            "application/mpegurl", "video/mpegurl", "video/x-mpegurl" -> MimeTypes.APPLICATION_M3U8
            "application/dash+xml", "video/vnd.mpeg.dash.mpd" -> MimeTypes.APPLICATION_MPD
            "video/mp2t", "video/mpeg2-ts", "video/mpegts", "video/x-mpegts", "video/mp2p" -> MimeTypes.VIDEO_MP2T
            "video/mp4", "video/x-m4v", "application/mp4" -> MimeTypes.VIDEO_MP4
            "audio/mp4", "audio/x-m4a" -> MimeTypes.AUDIO_MP4
            "video/x-matroska", "video/mkv", "video/matroska" -> MimeTypes.VIDEO_MATROSKA
            "video/webm" -> MimeTypes.VIDEO_WEBM
            "audio/webm" -> MimeTypes.AUDIO_WEBM
            "video/x-flv", "video/flv" -> MimeTypes.VIDEO_FLV
            "video/x-msvideo", "video/avi" -> MimeTypes.VIDEO_AVI
            "audio/mpeg", "audio/mp3" -> MimeTypes.AUDIO_MPEG
            "audio/aac", "audio/aacp", "audio/x-aac" -> MimeTypes.AUDIO_AAC
            "audio/ogg", "application/ogg" -> MimeTypes.AUDIO_OGG
            "application/x-rtsp" -> MimeTypes.APPLICATION_RTSP
            else -> null // octet-stream, text/plain, text/html … sagen nichts über den Container aus
        }
    }

    /** Erkennt eine HLS-Playlist an den ersten Bytes (manche Server liefern sie als `text/plain`). */
    fun sniff(head: ByteArray): String? {
        val text = String(head, Charsets.ISO_8859_1).trimStart('\uFEFF', '\u00EF', '\u00BB', '\u00BF', ' ', '\r', '\n', '\t')
        return when {
            text.startsWith("#EXTM3U") -> MimeTypes.APPLICATION_M3U8
            head.isNotEmpty() && head[0] == TS_SYNC_BYTE -> MimeTypes.VIDEO_MP2T
            text.startsWith("<?xml") && "<MPD" in text -> MimeTypes.APPLICATION_MPD
            else -> null
        }
    }

    fun fromExtension(extension: String): String? = when (extension.lowercase()) {
        "m3u8" -> MimeTypes.APPLICATION_M3U8
        "mpd" -> MimeTypes.APPLICATION_MPD
        "ts", "mts", "m2ts", "trp" -> MimeTypes.VIDEO_MP2T
        "mp4", "m4v" -> MimeTypes.VIDEO_MP4
        "m4a" -> MimeTypes.AUDIO_MP4
        "mkv" -> MimeTypes.VIDEO_MATROSKA
        "webm" -> MimeTypes.VIDEO_WEBM
        "flv" -> MimeTypes.VIDEO_FLV
        "avi" -> MimeTypes.VIDEO_AVI
        "mp3" -> MimeTypes.AUDIO_MPEG
        "aac" -> MimeTypes.AUDIO_AAC
        "ogg", "oga" -> MimeTypes.AUDIO_OGG
        else -> null
    }

    fun schemeOf(url: String): String =
        url.substringBefore("://", missingDelimiterValue = "").lowercase().takeIf { s -> s.all { it.isLetterOrDigit() || it in "+.-" } }.orEmpty()

    /** Pfad ohne Schema, Host, Query und Fragment. */
    private fun pathOf(url: String): String {
        val noFragment = url.substringBefore('#').substringBefore('?')
        val afterScheme = if ("://" in noFragment) noFragment.substringAfter("://") else noFragment
        return if ('/' in afterScheme) "/" + afterScheme.substringAfter('/') else ""
    }

    private fun queryHint(query: String): String? {
        if (query.isEmpty()) return null
        for (part in query.split('&')) {
            val key = part.substringBefore('=').lowercase()
            val value = part.substringAfter('=', missingDelimiterValue = "").lowercase()
            if (key in QUERY_TYPE_KEYS) {
                when (value) {
                    "m3u8", "hls" -> return MimeTypes.APPLICATION_M3U8
                    "ts", "mpegts" -> return MimeTypes.VIDEO_MP2T
                    "mpd", "dash" -> return MimeTypes.APPLICATION_MPD
                }
            }
        }
        return null
    }

    /**
     * Xtream liefert Live/Timeshift ohne Endung als MPEG-TS: `/live/u/p/123`, `/timeshift/u/p/…` und die
     * Kurzform `/u/p/123` (nur bei Live, sonst zu unspezifisch).
     */
    private fun isXtreamTsPath(path: String, isLive: Boolean): Boolean {
        val segments = path.split('/').filter { it.isNotEmpty() }
        val last = segments.lastOrNull() ?: return false
        if ('.' in last) return false
        return when {
            segments.size >= 4 && segments[segments.size - 4].equals("live", ignoreCase = true) -> true
            segments.any { it.equals("timeshift", ignoreCase = true) } -> true
            isLive && segments.size == 3 && last.all { it.isDigit() } -> true
            else -> false
        }
    }

    private const val TS_SYNC_BYTE: Byte = 0x47
    private val QUERY_TYPE_KEYS = setOf("extension", "output", "format", "type")
}
