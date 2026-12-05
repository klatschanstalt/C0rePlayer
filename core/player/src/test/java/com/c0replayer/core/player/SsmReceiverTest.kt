package com.c0replayer.core.player

import com.c0replayer.core.model.MulticastUrl
import com.c0replayer.core.player.network.MembershipChannel
import com.c0replayer.core.player.network.SsmReceiver
import com.google.common.truth.Truth.assertThat
import java.io.IOException
import java.net.DatagramSocket
import java.net.InetAddress
import org.junit.Assert.assertThrows
import org.junit.Test

class SsmReceiverTest {
    private class FakeChannel(val failJoin: Boolean = false) : MembershipChannel {
        val calls = mutableListOf<String>()
        val socket = DatagramSocket(null)
        override fun bind(port: Int) { calls += "bind:$port" }
        override fun join(group: InetAddress, source: InetAddress) {
            calls += "join:${group.hostAddress}:${source.hostAddress}"
            if (failJoin) throw IOException("join failed")
        }
        override fun socket(): DatagramSocket = socket
        override fun close() { calls += "close" }
    }

    @Test
    fun joinsGroupWithSource() {
        val fake = FakeChannel()
        var ipv6Requested: Boolean? = null
        val target = MulticastUrl.parse("udp://10.0.0.5@232.1.1.1:5000")!!
        val receiver = SsmReceiver.open(target, { ipv6 -> ipv6Requested = ipv6; fake })
        assertThat(fake.calls).containsExactly("bind:5000", "join:232.1.1.1:10.0.0.5").inOrder()
        assertThat(ipv6Requested).isFalse()
        receiver.close()
        assertThat(fake.calls).contains("close")
    }

    @Test
    fun ipv6UsesInet6Channel() {
        val fake = FakeChannel()
        var ipv6Requested: Boolean? = null
        val target = MulticastUrl.parse("udp://[2001:db8::1]@[ff3e::8000:1]:5004")!!
        SsmReceiver.open(target, { ipv6 -> ipv6Requested = ipv6; fake }).close()
        assertThat(ipv6Requested).isTrue()
        assertThat(fake.calls[1]).startsWith("join:")
    }

    @Test
    fun failedJoinClosesChannelAndThrowsIoException() {
        val fake = FakeChannel(failJoin = true)
        val target = MulticastUrl.parse("udp://10.0.0.5@232.1.1.1:5000")!!
        assertThrows(IOException::class.java) { SsmReceiver.open(target, { fake }) }
        assertThat(fake.calls).contains("close")
    }

    @Test
    fun requiresSource() {
        val target = MulticastUrl.parse("udp://@239.1.1.1:5000")!!
        assertThrows(IllegalArgumentException::class.java) { SsmReceiver.open(target, { FakeChannel() }) }
    }
}
