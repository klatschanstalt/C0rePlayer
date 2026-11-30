package com.c0replayer.core.parsers.io

import java.io.BufferedInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import org.tukaani.xz.XZInputStream
import java.util.zip.GZIPInputStream

object StreamSupport {
    private const val BUFFER = 64 * 1024

    /** Standard-Limit der entpackten Größe (Schutz vor Dekompressionsbomben). */
    const val DEFAULT_MAX_UNCOMPRESSED_BYTES: Long = 2L * 1024 * 1024 * 1024

    /** Speicherlimit des XZ-Decoders in KiB (256 MiB). */
    const val XZ_MEMORY_LIMIT_KIB: Int = 256 * 1024

    private val XZ_MAGIC = intArrayOf(0xFD, 0x37, 0x7A, 0x58, 0x5A, 0x00)

    /**
     * Erkennt gzip (1F 8B) und xz (FD 37 7A 58 5A 00) anhand der Magic Bytes - unabhaengig von Dateiendung oder Content-Type.
     * Entpackte Daten sind auf [maxUncompressedBytes] begrenzt (sonst [IOException]).
     */
    fun maybeGunzip(input: InputStream, maxUncompressedBytes: Long = DEFAULT_MAX_UNCOMPRESSED_BYTES): InputStream {
        val buffered = if (input is BufferedInputStream) input else BufferedInputStream(input, BUFFER)
        buffered.mark(XZ_MAGIC.size)
        val head = IntArray(XZ_MAGIC.size) { buffered.read() }
        buffered.reset()
        return when {
            head[0] == 0x1F && head[1] == 0x8B ->
                BufferedInputStream(LimitedInputStream(GZIPInputStream(buffered, BUFFER), maxUncompressedBytes), BUFFER)
            head.contentEquals(XZ_MAGIC) ->
                BufferedInputStream(
                    LimitedInputStream(XZInputStream(buffered, XZ_MEMORY_LIMIT_KIB), maxUncompressedBytes),
                    BUFFER,
                )
            else -> buffered
        }
    }

    /** Zaehlender Stream, der beim Ueberschreiten des Limits eine [IOException] wirft. */
    private class LimitedInputStream(input: InputStream, private val limit: Long) : FilterInputStream(input) {
        private var count = 0L

        private fun account(n: Int) {
            if (n > 0) {
                count += n
                if (count > limit) throw IOException("Entpackte Daten ueberschreiten das Limit von $limit Bytes")
            }
        }

        override fun read(): Int {
            val b = super.read()
            if (b >= 0) account(1)
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            account(n)
            return n
        }

        override fun skip(n: Long): Long {
            val s = super.skip(n)
            if (s > 0) account(s.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            return s
        }

        override fun markSupported(): Boolean = false
    }
}
