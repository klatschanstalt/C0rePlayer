package com.c0replayer.core.player.recording

import java.net.URI

data class HlsVariant(val uri: String, val bandwidth: Long)

data class HlsSegment(val uri: String, val sequence: Long, val durationSec: Double)

sealed interface HlsPlaylist {
    /** Master-Playlist; [protected] bei `#EXT-X-SESSION-KEY` mit Verschlüsselung. */
    data class Master(val variants: List<HlsVariant>, val protected: Boolean) : HlsPlaylist

    /**
     * Media-Playlist. [protected], sobald ein `#EXT-X-KEY` mit einer anderen Methode als `NONE` vorkommt
     * (AES-128, SAMPLE-AES, DRM-Schlüssel) – solche Streams werden nicht aufgenommen.
     */
    data class Media(
        val targetDurationSec: Double,
        val segments: List<HlsSegment>,
        val endList: Boolean,
        val protected: Boolean,
        val initSegmentUri: String?,
    ) : HlsPlaylist
}

/**
 * Minimaler HLS-Parser (RFC 8216) für die Aufnahme: Varianten, Segmente mit Sequenznummer, Init-Segment
 * (`#EXT-X-MAP`), Ende-Markierung und Verschlüsselung. Relative URIs werden gegen [parse]s `baseUrl`
 * aufgelöst. Kein Anspruch auf Vollständigkeit (Byte-Ranges, Low-Latency-Teile werden ignoriert).
 */
object HlsPlaylistParser {

    fun parse(text: String, baseUrl: String): HlsPlaylist? {
        val lines = text.lineSequence().map { it.trim().trimStart('\uFEFF') }.filter { it.isNotEmpty() }.toList()
        if (lines.firstOrNull()?.startsWith("#EXTM3U") != true) return null
        return if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) parseMaster(lines, baseUrl) else parseMedia(lines, baseUrl)
    }

    private fun parseMaster(lines: List<String>, baseUrl: String): HlsPlaylist.Master {
        val variants = mutableListOf<HlsVariant>()
        var protected = false
        var pendingBandwidth: Long? = null
        for (line in lines) {
            when {
                line.startsWith("#EXT-X-SESSION-KEY:") -> protected = protected || isEncrypted(line)
                line.startsWith("#EXT-X-STREAM-INF:") ->
                    pendingBandwidth = attribute(line, "BANDWIDTH")?.toLongOrNull() ?: attribute(line, "AVERAGE-BANDWIDTH")?.toLongOrNull() ?: 0
                !line.startsWith("#") && pendingBandwidth != null -> {
                    variants += HlsVariant(resolve(baseUrl, line), pendingBandwidth)
                    pendingBandwidth = null
                }
            }
        }
        return HlsPlaylist.Master(variants, protected)
    }

    private fun parseMedia(lines: List<String>, baseUrl: String): HlsPlaylist.Media {
        var targetDuration = 0.0
        var sequence = 0L
        var pendingDuration: Double? = null
        var endList = false
        var protected = false
        var initUri: String? = null
        val segments = mutableListOf<HlsSegment>()
        for (line in lines) {
            when {
                line.startsWith("#EXT-X-TARGETDURATION:") -> targetDuration = line.substringAfter(':').toDoubleOrNull() ?: 0.0
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> sequence = line.substringAfter(':').toLongOrNull() ?: 0L
                line.startsWith("#EXT-X-KEY:") -> protected = protected || isEncrypted(line)
                line.startsWith("#EXT-X-MAP:") -> attribute(line, "URI")?.let { initUri = resolve(baseUrl, it) }
                line.startsWith("#EXT-X-ENDLIST") -> endList = true
                line.startsWith("#EXTINF:") -> pendingDuration = line.substringAfter(':').substringBefore(',').toDoubleOrNull() ?: 0.0
                !line.startsWith("#") -> {
                    segments += HlsSegment(resolve(baseUrl, line), sequence++, pendingDuration ?: 0.0)
                    pendingDuration = null
                }
            }
        }
        return HlsPlaylist.Media(targetDuration, segments, endList, protected, initUri)
    }

    private fun isEncrypted(line: String): Boolean = !attribute(line, "METHOD").equals("NONE", ignoreCase = true)

    /** Liest ein Attribut `NAME=wert` oder `NAME="wert"` aus einer Tag-Zeile. */
    internal fun attribute(line: String, name: String): String? {
        val attributes = line.substringAfter(':', missingDelimiterValue = "")
        var index = 0
        while (index < attributes.length) {
            val eq = attributes.indexOf('=', index).takeIf { it >= 0 } ?: return null
            val key = attributes.substring(index, eq).trim()
            val valueStart = eq + 1
            val (value, next) = if (attributes.getOrNull(valueStart) == '"') {
                val close = attributes.indexOf('"', valueStart + 1).takeIf { it >= 0 } ?: attributes.length
                attributes.substring(valueStart + 1, close) to (attributes.indexOf(',', close).takeIf { it >= 0 }?.plus(1) ?: attributes.length)
            } else {
                val comma = attributes.indexOf(',', valueStart).takeIf { it >= 0 } ?: attributes.length
                attributes.substring(valueStart, comma) to comma + 1
            }
            if (key.equals(name, ignoreCase = true)) return value
            index = next
        }
        return null
    }

    internal fun resolve(baseUrl: String, reference: String): String {
        if ("://" in reference) return reference
        return try {
            URI(baseUrl).resolve(URI(reference.replace(" ", "%20"))).toString()
        } catch (_: Exception) {
            // Fallback für URLs, die java.net.URI ablehnt (z. B. Sonderzeichen in Tokens).
            val base = baseUrl.substringBefore('?').substringBefore('#')
            if (reference.startsWith("/")) {
                base.substringBefore("://") + "://" + base.substringAfter("://").substringBefore('/') + reference
            } else {
                base.substringBeforeLast('/') + "/" + reference
            }
        }
    }
}
