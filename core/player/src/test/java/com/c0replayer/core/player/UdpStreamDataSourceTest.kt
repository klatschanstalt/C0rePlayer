package com.c0replayer.core.player

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.UdpDataSource
import com.c0replayer.core.player.network.UdpStreamDataSource
import com.google.common.truth.Truth.assertThat
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.StandardSocketOptions
import kotlin.concurrent.thread
import org.junit.Assert.assertThrows
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Empfangspfad für `udp://`/`rtp://` mit echten Sockets über die lokale Maschine: Unicast, RTP-Entpackung und
 * Multicast (Gruppe beitreten, Pakete über IP_MULTICAST_LOOP lokal zustellen). Ersetzt keinen Test im echten
 * IPTV-Netz (IGMP über Router/WLAN), prüft aber Socket-Aufbau, Gruppenbeitritt und Datenweitergabe an ExoPlayer.
 */
@UnstableApi
@RunWith(RobolectricTestRunner::class)
class UdpStreamDataSourceTest {

    private fun freePort(): Int = DatagramSocket(0).use { it.localPort }

    /** Zwei MPEG-TS-Pakete (je 188 Byte, Sync-Byte 0x47) mit unterscheidbarem Inhalt. */
    private fun tsPayload(): ByteArray = ByteArray(2 * 188) { i -> if (i % 188 == 0) 0x47 else (i % 251).toByte() }

    private fun readExactly(source: UdpStreamDataSource, size: Int): ByteArray {
        val out = ByteArray(size)
        var done = 0
        while (done < size) done += source.read(out, done, size - done)
        return out
    }

    /** Sendet [payload] wiederholt, bis [stop] gesetzt ist (Empfänger tritt evtl. erst nach dem ersten Paket bei). */
    private fun sender(send: () -> Unit, stop: () -> Boolean) = thread(isDaemon = true) {
        while (!stop()) {
            send()
            Thread.sleep(50)
        }
    }

    @Test
    fun unicastTsIsPassedThroughUnchanged() {
        val port = freePort()
        val payload = tsPayload()
        val source = UdpStreamDataSource(socketTimeoutMs = 3_000)
        source.open(DataSpec(Uri.parse("udp://127.0.0.1:$port")))
        var stop = false
        val out = DatagramSocket()
        val t = sender({ out.send(DatagramPacket(payload, payload.size, InetAddress.getLoopbackAddress(), port)) }) { stop }
        try {
            assertThat(readExactly(source, payload.size)).isEqualTo(payload)
        } finally {
            stop = true
            t.join()
            out.close()
            source.close()
        }
    }

    @Test
    fun rtpHeaderIsStrippedBeforeExoPlayer() {
        val port = freePort()
        val payload = tsPayload()
        // RTP v2, kein CSRC/Padding/Extension, Payload-Typ 33 (MP2T), Sequenz/Zeitstempel/SSRC beliebig.
        val header = byteArrayOf(0x80.toByte(), 33, 0, 1, 0, 0, 0, 1, 0x12, 0x34, 0x56, 0x78)
        val datagram = header + payload
        val source = UdpStreamDataSource(socketTimeoutMs = 3_000)
        source.open(DataSpec(Uri.parse("rtp://127.0.0.1:$port")))
        var stop = false
        val out = DatagramSocket()
        val t = sender({ out.send(DatagramPacket(datagram, datagram.size, InetAddress.getLoopbackAddress(), port)) }) { stop }
        try {
            assertThat(readExactly(source, payload.size)).isEqualTo(payload)
        } finally {
            stop = true
            t.join()
            out.close()
            source.close()
        }
    }

    /** Kann dieser Host Multicast lokal zustellen? (Manche Hosts/Firewalls verwerfen es; GitHub-Runner können es.) */
    private fun hostSupportsLocalMulticast(): Boolean = runCatching {
        val port = freePort()
        val group = InetAddress.getByName("239.255.42.43")
        MulticastSocket(port).use { receiver ->
            receiver.joinGroup(InetSocketAddress(group, port), null)
            receiver.soTimeout = 1_000
            MulticastSocket().use { s ->
                s.timeToLive = 1
                s.send(DatagramPacket(byteArrayOf(1), 1, InetSocketAddress(group, port)))
            }
            receiver.receive(DatagramPacket(ByteArray(8), 8))
            true
        }
    }.getOrDefault(false)

    @Test
    fun multicastGroupIsJoinedAndReceived() {
        assumeTrue("Host stellt Multicast nicht lokal zu – Test nur aussagekräftig in CI", hostSupportsLocalMulticast())
        val port = freePort()
        val group = InetAddress.getByName("239.255.42.42")
        val payload = tsPayload()
        val source = UdpStreamDataSource(socketTimeoutMs = 5_000)
        source.open(DataSpec(Uri.parse("udp://@239.255.42.42:$port")))
        var stop = false
        val out = MulticastSocket().apply {
            timeToLive = 1 // nur lokales Segment; IP_MULTICAST_LOOP stellt auf derselben Maschine zu
            setOption(StandardSocketOptions.IP_MULTICAST_LOOP, true)
            // Kein festes Interface: der Kernel wählt wie beim Gruppenbeitritt des Empfängers (joinGroup(…, null)).
        }
        val t = sender({ out.send(DatagramPacket(payload, payload.size, InetSocketAddress(group, port))) }) { stop }
        try {
            assertThat(readExactly(source, payload.size)).isEqualTo(payload)
        } finally {
            stop = true
            t.join()
            out.close()
            source.close()
        }
    }

    @Test
    fun missingPortIsAPermanentConfigurationError() {
        val source = UdpStreamDataSource()
        assertThrows(UdpDataSource.UdpDataSourceException::class.java) {
            source.open(DataSpec(Uri.parse("udp://@239.255.42.42")))
        }
    }
}
