package com.c0replayer.desktop.app

import okhttp3.HttpUrl

/** Gruende, aus denen ein HLS-Download nicht (mehr) moeglich ist. */
enum class HlsFailure { LIVE, DRM, DISK_FULL, INVALID, NETWORK }

class HlsException(val failure: HlsFailure, message: String, cause: Throwable? = null) : Exception(message, cause)

/** Schluessel (nur AES-128, identity); `iv == null` bedeutet: IV aus der Sequenznummer. */
class HlsKey(val url: String, val iv: ByteArray?)

/** `#EXT-X-MAP` (Init-Segment fuer fMP4). */
data class HlsMap(val url: String, val length: Long?, val offset: Long?, val keyUrl: String?, val keyIv: ByteArray?) {
    /** Identitaet fuer den Vergleich "gleiches Init-Segment" (ohne Schluesselbytes). */
    val ident: String get() = "$url|$length|$offset"
}

class HlsSegment(
    val url: String,
    val length: Long?,
    val offset: Long?,
    val sequence: Long,
    val key: HlsKey?,
    val map: HlsMap?,
)

class HlsMediaPlaylist(val segments: List<HlsSegment>, val endList: Boolean, val playlistType: String?) {
    val isFmp4: Boolean get() = segments.any { it.map != null }
}

class HlsVariant(val url: String, val bandwidth: Long, val height: Int, val audioGroup: String?)

class HlsRendition(
    val type: String,
    val groupId: String,
    val url: String?,
    val default: Boolean,
    val autoselect: Boolean,
    val language: String?,
)

class HlsMaster(val variants: List<HlsVariant>, val renditions: List<HlsRendition>)

/** Reiner Text-Parser fuer HLS-Playlists (JVM-testbar, ohne Netzwerk). */
object HlsParser {
    private val ATTR = Regex("""([A-Z0-9-]+)=("[^"]*"|[^,]*)""")

    /** `true` bei `#EXTM3U`-Kopf (BOM und fuehrende Leerzeichen toleriert). */
    fun looksLikeHls(text: String): Boolean = text.trimStart('﻿', ' ', '\t', '\r', '\n').startsWith("#EXTM3U")

    /** Endungs-Heuristik fuer URLs (vor dem ersten Request). */
    fun isHlsUrl(url: String): Boolean = url.substringBefore('?').substringBefore('#').lowercase().endsWith(".m3u8")

    fun isHlsContentType(type: String?): Boolean = type.orEmpty().lowercase().let { "mpegurl" in it }

    fun isMaster(text: String): Boolean = "#EXT-X-STREAM-INF" in text

    internal fun attrs(s: String): Map<String, String> =
        ATTR.findAll(s).associate { it.groupValues[1] to it.groupValues[2].trim().removeSurrounding("\"") }

    private fun resolve(base: HttpUrl, ref: String): String =
        base.resolve(ref)?.toString() ?: throw HlsException(HlsFailure.INVALID, "Ungueltige URL in Playlist")

    fun parseMaster(text: String, base: HttpUrl): HlsMaster {
        val variants = ArrayList<HlsVariant>()
        val renditions = ArrayList<HlsRendition>()
        var pending: Map<String, String>? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-STREAM-INF:") -> pending = attrs(line.substringAfter(':'))
                line.startsWith("#EXT-X-MEDIA:") -> {
                    val a = attrs(line.substringAfter(':'))
                    renditions += HlsRendition(
                        type = a["TYPE"].orEmpty().uppercase(),
                        groupId = a["GROUP-ID"].orEmpty(),
                        url = a["URI"]?.let { resolve(base, it) },
                        default = a["DEFAULT"].equals("YES", true),
                        autoselect = a["AUTOSELECT"].equals("YES", true),
                        language = a["LANGUAGE"],
                    )
                }
                line.isNotEmpty() && !line.startsWith("#") -> {
                    val a = pending
                    if (a != null) {
                        val height = a["RESOLUTION"]?.substringAfter('x', "")?.toIntOrNull() ?: 0
                        val bw = a["BANDWIDTH"]?.toLongOrNull() ?: a["AVERAGE-BANDWIDTH"]?.toLongOrNull() ?: 0L
                        variants += HlsVariant(resolve(base, line), bw, height, a["AUDIO"])
                    }
                    pending = null
                }
            }
        }
        return HlsMaster(variants, renditions)
    }

    /**
     * Waehlt die beste Variante nach Bandbreite/Aufloesung; mit [maxHeight] wird die hoechste Variante
     * darunter bevorzugt (gibt es keine, die niedrigste).
     */
    fun pickVariant(variants: List<HlsVariant>, maxHeight: Int? = null): HlsVariant? {
        if (variants.isEmpty()) return null
        val order = compareBy<HlsVariant>({ it.bandwidth }, { it.height })
        if (maxHeight != null) {
            val allowed = variants.filter { it.height in 1..maxHeight || it.height == 0 }
            return if (allowed.isNotEmpty()) allowed.maxWith(order) else variants.minWith(order)
        }
        return variants.maxWith(order)
    }

    /** Externe Audio-Rendition (mit eigener URI) der Gruppe: DEFAULT vor AUTOSELECT vor erster. */
    fun pickAudio(master: HlsMaster, variant: HlsVariant): HlsRendition? {
        val group = variant.audioGroup ?: return null
        val list = master.renditions.filter { it.type == "AUDIO" && it.groupId == group && it.url != null }
        return list.firstOrNull { it.default } ?: list.firstOrNull { it.autoselect } ?: list.firstOrNull()
    }

    private fun parseIv(value: String?): ByteArray? {
        val hex = value?.removePrefix("0x")?.removePrefix("0X") ?: return null
        if (hex.isEmpty() || hex.length > 32 || !hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            throw HlsException(HlsFailure.INVALID, "Ungueltiger IV")
        }
        val padded = hex.padStart(32, '0')
        return ByteArray(16) { padded.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }

    /** IV aus der Mediensequenz (128 Bit big-endian), wenn der Key-Tag keinen IV enthaelt. */
    fun ivFromSequence(sequence: Long): ByteArray {
        val iv = ByteArray(16)
        for (i in 0 until 8) iv[15 - i] = (sequence ushr (8 * i)).toByte()
        return iv
    }

    private fun parseRange(value: String): Pair<Long, Long?> {
        val len = value.substringBefore('@').toLongOrNull() ?: throw HlsException(HlsFailure.INVALID, "Ungueltige BYTERANGE")
        return len to value.substringAfter('@', "").toLongOrNull()
    }

    fun parseMedia(text: String, base: HttpUrl): HlsMediaPlaylist {
        val segments = ArrayList<HlsSegment>()
        var seq = 0L
        var type: String? = null
        var end = false
        var key: HlsKey? = null
        var map: HlsMap? = null
        var pendingRange: Pair<Long, Long?>? = null
        val lastEnd = HashMap<String, Long>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> seq = line.substringAfter(':').trim().toLongOrNull() ?: 0L
                line.startsWith("#EXT-X-PLAYLIST-TYPE:") -> type = line.substringAfter(':').trim().uppercase()
                line.startsWith("#EXT-X-ENDLIST") -> end = true
                line.startsWith("#EXT-X-KEY:") -> {
                    val a = attrs(line.substringAfter(':'))
                    when (a["METHOD"]?.uppercase()) {
                        "NONE" -> key = null
                        "AES-128" -> {
                            val fmt = a["KEYFORMAT"] ?: "identity"
                            if (!fmt.equals("identity", true)) throw HlsException(HlsFailure.DRM, "DRM-Schluesselformat $fmt")
                            val uri = a["URI"] ?: throw HlsException(HlsFailure.INVALID, "Schluessel ohne URI")
                            key = HlsKey(resolve(base, uri), parseIv(a["IV"]))
                        }
                        else -> throw HlsException(HlsFailure.DRM, "Verschluesselung ${a["METHOD"]}")
                    }
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    val a = attrs(line.substringAfter(':'))
                    val uri = a["URI"] ?: throw HlsException(HlsFailure.INVALID, "MAP ohne URI")
                    val r = a["BYTERANGE"]?.let { parseRange(it) }
                    map = HlsMap(resolve(base, uri), r?.first, r?.let { it.second ?: 0L }, key?.url, key?.iv)
                }
                line.startsWith("#EXT-X-BYTERANGE:") -> pendingRange = parseRange(line.substringAfter(':').trim())
                line.isNotEmpty() && !line.startsWith("#") -> {
                    val url = resolve(base, line)
                    val r = pendingRange
                    var offset: Long? = null
                    var length: Long? = null
                    if (r != null) {
                        length = r.first
                        offset = r.second ?: (lastEnd[url] ?: 0L)
                        lastEnd[url] = offset + length
                    }
                    segments += HlsSegment(url, length, offset, seq, key, map)
                    seq++
                    pendingRange = null
                }
            }
        }
        return HlsMediaPlaylist(segments, end, type)
    }
}
