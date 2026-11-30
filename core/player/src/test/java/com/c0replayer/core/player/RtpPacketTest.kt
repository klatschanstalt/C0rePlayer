package com.c0replayer.core.player

import com.c0replayer.core.player.network.MulticastLockHolder
import com.c0replayer.core.player.network.RtpPacket
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RtpPacketTest {

    private fun tsPayload(packets: Int = 1) = ByteArray(188 * packets) { if (it % 188 == 0) 0x47 else 0x11 }

    private fun rtp(payload: ByteArray, csrc: Int = 0, extensionWords: Int = -1, padding: Int = 0): ByteArray {
        var first = 0x80 or csrc
        if (extensionWords >= 0) first = first or 0x10
        if (padding > 0) first = first or 0x20
        val header = ByteArray(12) { 0 }.also { it[0] = first.toByte(); it[1] = 33 } // PT 33 = MP2T
        val csrcBytes = ByteArray(4 * csrc)
        val extension = if (extensionWords >= 0) {
            byteArrayOf(0, 0, (extensionWords shr 8).toByte(), extensionWords.toByte()) + ByteArray(4 * extensionWords)
        } else {
            ByteArray(0)
        }
        val pad = if (padding > 0) ByteArray(padding - 1) + byteArrayOf(padding.toByte()) else ByteArray(0)
        return header + csrcBytes + extension + payload + pad
    }

    @Test
    fun rawTs_isPassedThrough() {
        val data = tsPayload(7)
        assertThat(RtpPacket.payloadRange(data, data.size)).isEqualTo(0 until data.size)
    }

    @Test
    fun plainRtp_stripsHeader() {
        val payload = tsPayload(7)
        val data = rtp(payload)
        val range = RtpPacket.payloadRange(data, data.size)!!
        assertThat(range).isEqualTo(12 until data.size)
        assertThat(data[range.first]).isEqualTo(0x47.toByte())
    }

    @Test
    fun csrcExtensionAndPadding_areSkipped() {
        val payload = tsPayload(2)
        val data = rtp(payload, csrc = 2, extensionWords = 3, padding = 4)
        val range = RtpPacket.payloadRange(data, data.size)!!
        assertThat(range.first).isEqualTo(12 + 8 + 4 + 12)
        assertThat(range.last + 1 - range.first).isEqualTo(payload.size)
        assertThat(data[range.first]).isEqualTo(0x47.toByte())
    }

    @Test
    fun truncatedRtp_isRejected() {
        val data = rtp(tsPayload(1), extensionWords = 200)
        assertThat(RtpPacket.payloadRange(data, 14)).isNull()
        assertThat(RtpPacket.payloadRange(byteArrayOf(0x80.toByte(), 0x21), 2)).isNull()
        assertThat(RtpPacket.payloadRange(ByteArray(0), 0)).isNull()
    }

    @Test
    fun multicastLock_onlyForUdpAndRtp() {
        assertThat(MulticastLockHolder.needsLock("udp://@239.0.0.1:1234")).isTrue()
        assertThat(MulticastLockHolder.needsLock(" RTP://239.0.0.1:5000")).isTrue()
        assertThat(MulticastLockHolder.needsLock("http://iptv.example.invalid/udp://x")).isFalse()
        assertThat(MulticastLockHolder.needsLock(null)).isFalse()
    }
}
