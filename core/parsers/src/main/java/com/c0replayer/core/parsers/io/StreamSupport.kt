package com.c0replayer.core.parsers.io

import java.io.BufferedInputStream
import java.io.InputStream
import org.tukaani.xz.XZInputStream
import java.util.zip.GZIPInputStream

object StreamSupport {
    private const val BUFFER = 64 * 1024

    private val XZ_MAGIC = intArrayOf(0xFD, 0x37, 0x7A, 0x58, 0x5A, 0x00)

    /** Erkennt gzip (1F 8B) und xz (FD 37 7A 58 5A 00) anhand der Magic Bytes - unabhaengig von Dateiendung oder Content-Type. */
    fun maybeGunzip(input: InputStream): InputStream {
        val buffered = if (input is BufferedInputStream) input else BufferedInputStream(input, BUFFER)
        buffered.mark(XZ_MAGIC.size)
        val head = IntArray(XZ_MAGIC.size) { buffered.read() }
        buffered.reset()
        return when {
            head[0] == 0x1F && head[1] == 0x8B -> BufferedInputStream(GZIPInputStream(buffered, BUFFER), BUFFER)
            head.contentEquals(XZ_MAGIC) -> BufferedInputStream(XZInputStream(buffered), BUFFER)
            else -> buffered
        }
    }
}
