package com.c0replayer.core.player.network

import com.c0replayer.core.model.MulticastTarget
import java.io.IOException
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.StandardProtocolFamily
import java.net.StandardSocketOptions
import java.nio.channels.DatagramChannel

/** Dünne Abstraktion über einen NIO-[DatagramChannel], damit die Join-Logik ohne Netzwerk testbar bleibt. */
interface MembershipChannel {
    fun bind(port: Int)

    /** Tritt `group` bei, nur Pakete von [source] (IGMPv3/MLDv2 Source-Specific). */
    fun join(group: InetAddress, source: InetAddress)

    /** Blockierender Socket zum Empfangen (`soTimeout` wird vom Aufrufer gesetzt). */
    fun socket(): DatagramSocket

    fun close()
}

/** Ergebnis von [SsmReceiver.open]: Socket plus Handle zum Schließen (Verlassen der Gruppe geschieht mit dem Schließen des Channels). */
class SsmReceiver private constructor(val socket: DatagramSocket, private val channel: MembershipChannel) {
    fun close() {
        runCatching { channel.close() }
        runCatching { socket.close() }
    }

    companion object {
        /** Öffnet einen Source-Specific-Multicast-Empfänger für [target] (muss [MulticastTarget.source] haben). */
        fun open(
            target: MulticastTarget,
            channelFactory: (ipv6: Boolean) -> MembershipChannel = ::NioMembershipChannel,
            resolve: (String) -> InetAddress = InetAddress::getByName, // nur Adress-Literale, kein DNS
        ): SsmReceiver {
            val sourceText = requireNotNull(target.source) { "SSM braucht eine Quelle" }
            val group = resolve(target.group)
            val source = resolve(sourceText)
            if (!group.isMulticastAddress) throw IOException("Keine Multicast-Gruppe: ${target.group}")
            val channel = channelFactory(target.isIpv6)
            try {
                channel.bind(target.port)
                channel.join(group, source)
                return SsmReceiver(channel.socket(), channel)
            } catch (e: Exception) {
                runCatching { channel.close() }
                throw if (e is IOException) e else IOException("SSM-Beitritt fehlgeschlagen", e)
            }
        }
    }
}

/** Echte Implementierung: Interface-Wahl wie bei IPTV üblich (aktiv, multicastfähig, kein Loopback, bevorzugt WLAN/Ethernet). */
internal class NioMembershipChannel(ipv6: Boolean) : MembershipChannel {
    private val channel: DatagramChannel = DatagramChannel.open(if (ipv6) StandardProtocolFamily.INET6 else StandardProtocolFamily.INET)
        .setOption(StandardSocketOptions.SO_REUSEADDR, true)

    override fun bind(port: Int) {
        channel.bind(InetSocketAddress(port))
    }

    override fun join(group: InetAddress, source: InetAddress) {
        val candidates = candidateInterfaces()
        var last: IOException? = null
        for (nif in candidates) {
            try {
                channel.join(group, nif, source)
                return
            } catch (e: IOException) {
                last = e
            }
        }
        throw last ?: IOException("Kein Netzwerk-Interface mit Multicast")
    }

    override fun socket(): DatagramSocket = channel.socket()

    override fun close() {
        channel.close()
    }

    private fun candidateInterfaces(): List<NetworkInterface> =
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { runCatching { it.isUp && it.supportsMulticast() && !it.isLoopback }.getOrDefault(false) }
            .sortedBy { nif ->
                val name = nif.name.lowercase()
                when {
                    name.startsWith("wlan") || name.startsWith("eth") || name.startsWith("en") -> 0
                    else -> 1
                }
            }
}
