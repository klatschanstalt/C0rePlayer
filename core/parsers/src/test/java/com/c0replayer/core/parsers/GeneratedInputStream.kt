package com.c0replayer.core.parsers

import java.io.InputStream

/**
 * Erzeugt Testdaten lazy Zeile für Zeile, damit auch Mock-Streams mit >100.000 Zeilen bzw. >100 MB
 * nie vollständig im Speicher liegen – so wird die Streaming-Eigenschaft der Parser mitgetestet.
 */
class GeneratedInputStream(lines: Sequence<String>) : InputStream() {
    private val iterator = lines.iterator()
    private var current: ByteArray = ByteArray(0)
    private var position = 0
    var bytesProduced = 0L
        private set

    private fun fill(): Boolean {
        while (position >= current.size) {
            if (!iterator.hasNext()) return false
            current = (iterator.next() + "\n").toByteArray(Charsets.UTF_8)
            position = 0
        }
        return true
    }

    override fun read(): Int {
        if (!fill()) return -1
        bytesProduced++
        return current[position++].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        if (!fill()) return -1
        val count = minOf(len, current.size - position)
        System.arraycopy(current, position, b, off, count)
        position += count
        bytesProduced += count
        return count
    }
}
