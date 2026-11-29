package com.c0replayer.core.parsers.io

import java.io.BufferedInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

object StreamSupport {
    private const val BUFFER = 64 * 1024

    /** Erkennt gzip anhand der Magic Bytes (1F 8B) – unabhängig von Dateiendung oder Content-Type. */
    fun maybeGunzip(input: InputStream): InputStream {
        val buffered = if (input is BufferedInputStream) input else BufferedInputStream(input, BUFFER)
        buffered.mark(2)
        val b1 = buffered.read()
        val b2 = buffered.read()
        buffered.reset()
        return if (b1 == 0x1F && b2 == 0x8B) BufferedInputStream(GZIPInputStream(buffered, BUFFER), BUFFER) else buffered
    }
}
