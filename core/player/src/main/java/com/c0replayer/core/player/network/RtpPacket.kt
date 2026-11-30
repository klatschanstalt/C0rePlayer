package com.c0replayer.core.player.network

/**
 * Bestimmt die Nutzdaten eines empfangenen UDP-Pakets. IPTV-Multicast kommt entweder als rohes MPEG-TS
 * (erstes Byte `0x47`) oder in RTP verpackt (RFC 3550: Version 2, 12-Byte-Header + CSRC-Liste +
 * optionale Erweiterung, optional Padding am Ende). Die Erkennung erfolgt pro Paket, damit auch
 * `udp://`-Adressen funktionieren, hinter denen eigentlich RTP steckt.
 */
object RtpPacket {

    /** Bereich `[start, end)` der Nutzdaten in [data] (gültige Länge [length]); `null` bei defektem RTP. */
    fun payloadRange(data: ByteArray, length: Int): IntRange? {
        if (length <= 0) return null
        val first = data[0].toInt() and 0xFF
        if (first == TS_SYNC_BYTE) return 0 until length
        if (first ushr 6 != RTP_VERSION) return 0 until length // weder TS noch RTP: unverändert durchreichen
        if (length < RTP_HEADER_SIZE) return null

        val csrcCount = first and 0x0F
        val hasExtension = first and 0x10 != 0
        val hasPadding = first and 0x20 != 0
        var start = RTP_HEADER_SIZE + 4 * csrcCount
        if (hasExtension) {
            if (start + 4 > length) return null
            val extensionWords = ((data[start + 2].toInt() and 0xFF) shl 8) or (data[start + 3].toInt() and 0xFF)
            start += 4 + 4 * extensionWords
        }
        var end = length
        if (hasPadding) end -= data[length - 1].toInt() and 0xFF
        if (start > end || start > length) return null
        return start until end
    }

    private const val TS_SYNC_BYTE = 0x47
    private const val RTP_VERSION = 2
    private const val RTP_HEADER_SIZE = 12
}
