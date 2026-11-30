package com.c0replayer.core.parsers.io

import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** Erkennt die Zeichenkodierung von Playlists (BOM, UTF-8 oder Fallback Windows-1252) ohne Komplett-Laden. */
object CharsetDetector {
    private const val SAMPLE = 64 * 1024
    private val LATIN1: Charset = runCatching { Charset.forName("windows-1252") }.getOrDefault(Charsets.ISO_8859_1)

    /** Liest nur [SAMPLE] Bytes voraus (mark/reset); der Stream bleibt danach vollstaendig lesbar. */
    fun detect(input: BufferedInputStream): Charset {
        input.mark(SAMPLE + 4)
        val buf = ByteArray(SAMPLE)
        var n = 0
        while (n < SAMPLE) {
            val r = input.read(buf, n, SAMPLE - n)
            if (r < 0) break
            n += r
        }
        input.reset()
        return detect(buf, n, endOfInput = n < SAMPLE)
    }

    fun detect(bytes: ByteArray, length: Int = bytes.size, endOfInput: Boolean = true): Charset {
        if (length >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) return Charsets.UTF_8
        if (length >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) return Charsets.UTF_16LE
        if (length >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) return Charsets.UTF_16BE
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        // endOfInput=false: eine am Puffer-Ende abgeschnittene Sequenz gilt nicht als Fehler.
        val result = decoder.decode(ByteBuffer.wrap(bytes, 0, length), java.nio.CharBuffer.allocate(length + 1), endOfInput)
        return if (result.isError) LATIN1 else Charsets.UTF_8
    }

    /** Oeffnet einen Zeilenleser mit erkannter Kodierung; ein BOM wird entfernt. */
    fun openReader(input: InputStream): BufferedReader {
        val buffered = if (input is BufferedInputStream) input else BufferedInputStream(input, SAMPLE)
        val charset = detect(buffered)
        val reader = BufferedReader(InputStreamReader(buffered, charset), SAMPLE)
        // BOM-Zeichen U+FEFF am Anfang verwerfen (UTF-8/UTF-16)
        reader.mark(1)
        if (reader.read() != 0xFEFF) reader.reset()
        return reader
    }
}
