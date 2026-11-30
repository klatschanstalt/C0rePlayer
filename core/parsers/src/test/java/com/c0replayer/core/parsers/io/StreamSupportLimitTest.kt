package com.c0replayer.core.parsers.io

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertThrows
import org.junit.Test

class StreamSupportLimitTest {
    private fun gzip(size: Int): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(ByteArray(size) { 'a'.code.toByte() }) }
        return out.toByteArray()
    }

    @Test
    fun `gzip unter dem Limit wird vollstaendig gelesen`() {
        val data = StreamSupport.maybeGunzip(ByteArrayInputStream(gzip(10_000)), 20_000).readBytes()
        assertThat(data.size).isEqualTo(10_000)
    }

    @Test
    fun `gzip ueber dem Limit wirft IOException`() {
        val stream = StreamSupport.maybeGunzip(ByteArrayInputStream(gzip(10_000)), 5_000)
        val e = assertThrows(IOException::class.java) { stream.readBytes() }
        assertThat(e.message).contains("Limit")
    }

    @Test
    fun `unkomprimierte Daten bleiben unberuehrt`() {
        val raw = ByteArray(100) { 1 }
        assertThat(StreamSupport.maybeGunzip(ByteArrayInputStream(raw), 10).readBytes()).isEqualTo(raw)
    }
}
