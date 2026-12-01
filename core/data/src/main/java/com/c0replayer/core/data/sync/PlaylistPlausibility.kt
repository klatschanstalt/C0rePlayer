package com.c0replayer.core.data.sync

import java.io.BufferedInputStream
import java.io.InputStream

/** Eine Antwort wurde als Playlist abgelehnt; [kind] (NOT_A_PLAYLIST / EMPTY_PLAYLIST_KEPT) bestimmt die lokalisierte Meldung. */
class PlaylistRejectedException(val kind: SyncFailureKind) : Exception(kind.name)

/** Reine Plausibilitätsprüfung der ersten Bytes einer M3U-Antwort (JVM-testbar). */
object PlaylistPlausibility {
    /** Typ-Codes fuer [com.c0replayer.core.common.AppError.Validation] des Verbindungstests (kein Anzeigetext). */
    const val NOT_A_PLAYLIST_CODE = "not_a_playlist"
    const val INVALID_ADDRESS_CODE = "invalid_address"
    const val HEAD_BYTES = 2048

    /** `true`, wenn der Anfang eindeutig keine Playlist ist (HTML-Fehlerseite, JSON-Fehler). */
    fun looksLikeNonPlaylist(head: ByteArray, length: Int = head.size, contentType: String? = null): Boolean {
        if (length >= 2 && head[0] == 0x1f.toByte() && head[1] == 0x8b.toByte()) return false // gzip: Inhalt nicht prüfbar
        val text = buildString {
            for (i in 0 until length) {
                val c = (head[i].toInt() and 0xff).toChar()
                if (c != '\u0000') append(c)
            }
        }.removePrefix("ï»¿").trimStart().lowercase()
        if (text.contains("#extm3u") || text.contains("#extinf")) return false
        if (contentType != null) {
            val type = contentType.lowercase()
            if ("text/html" in type || "application/json" in type || "xhtml" in type) return true
        }
        return text.startsWith("<!doctype") || text.startsWith("<html") || "<html" in text || "<head" in text ||
            text.startsWith("{") || text.startsWith("[")
    }

    /** Liest bis zu [HEAD_BYTES] Bytes, ohne sie zu verbrauchen; der zurückgegebene Stream beginnt wieder am Anfang. */
    fun peek(input: InputStream): Pair<InputStream, ByteArray> {
        val buffered = BufferedInputStream(input, 8192)
        buffered.mark(HEAD_BYTES * 2)
        val buf = ByteArray(HEAD_BYTES)
        var n = 0
        while (n < buf.size) {
            val r = buffered.read(buf, n, buf.size - n)
            if (r < 0) break
            n += r
        }
        buffered.reset()
        return buffered to buf.copyOf(n)
    }
}
