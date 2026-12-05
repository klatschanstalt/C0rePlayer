package com.c0replayer.core.player.network

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.UdpDataSource
import com.c0replayer.core.model.MulticastUrl
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.SocketAddress
import java.net.SocketTimeoutException

/** `udp://` bzw. `rtp://` – außerhalb der `@UnstableApi`-Klasse, damit Aufrufer kein Opt-in brauchen. */
fun isUdpScheme(scheme: String?): Boolean = scheme?.lowercase() in setOf("udp", "rtp")

/**
 * Empfängt IPTV über `udp://` und `rtp://` (Unicast oder Multicast, z. B. `udp://@239.0.0.1:1234`).
 * RTP-Header werden pro Paket entfernt ([RtpPacket]), sodass ExoPlayer reines MPEG-TS sieht.
 * Mit Quelle (`udp://quelle@gruppe:port`, `?sources=`) wird per Source-Specific Multicast beigetreten ([SsmReceiver]).
 * Für Multicast über WLAN muss die Engine zusätzlich einen `MulticastLock` halten.
 */
@UnstableApi
class UdpStreamDataSource(
    private val socketTimeoutMs: Int = DEFAULT_SOCKET_TIMEOUT_MS,
    private val ssmFactory: (Boolean) -> MembershipChannel = ::NioMembershipChannel,
) : BaseDataSource(/* isNetwork = */ true) {

    private val buffer = ByteArray(MAX_PACKET_SIZE)
    private val packet = DatagramPacket(buffer, 0, MAX_PACKET_SIZE)
    private var socket: DatagramSocket? = null
    private var multicastGroup: InetSocketAddress? = null
    private var ssmReceiver: SsmReceiver? = null
    private var uri: Uri? = null
    private var readPosition = 0
    private var readEnd = 0
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        val host = dataSpec.uri.host?.takeIf { it.isNotBlank() }
        val port = (MulticastUrl.parse(dataSpec.uri.toString())?.port ?: dataSpec.uri.port).takeIf { it in 1..65535 }
            ?: throw UdpDataSource.UdpDataSourceException(
                // Fehlender Port ist ein dauerhafter Konfigurationsfehler, kein Netzwerkproblem → kein Reconnect.
                IOException("UDP/RTP-Adresse ohne Port"), PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK,
            )
        transferInitializing(dataSpec)
        try {
            val ssmTarget = MulticastUrl.parse(dataSpec.uri.toString())?.takeIf { it.isSourceSpecific }
            val address = if (ssmTarget == null) host?.let(InetAddress::getByName) else null
            socket = if (ssmTarget != null) {
                // Source-Specific Multicast (`udp://quelle@gruppe:port`): Beitritt über NIO mit Quelle (IGMPv3/MLDv2).
                SsmReceiver.open(ssmTarget, ssmFactory).also { ssmReceiver = it }.socket
            } else if (address != null && address.isMulticastAddress) {
                MulticastSocket(port).apply {
                    // Interface null = Standard-Interface des Systems (wie das veraltete joinGroup(InetAddress)).
                    val group = InetSocketAddress(address, port)
                    joinGroup(group, null)
                    multicastGroup = group
                }
            } else {
                // Unicast: auf dem Port lauschen; eine konkrete Adresse bindet nur, wenn sie lokal ist.
                DatagramSocket(null as SocketAddress?).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(port))
                }
            }
            socket?.soTimeout = socketTimeoutMs
        } catch (e: SecurityException) {
            throw UdpDataSource.UdpDataSourceException(e, PlaybackException.ERROR_CODE_IO_NO_PERMISSION)
        } catch (e: IOException) {
            throw UdpDataSource.UdpDataSourceException(e, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        }
        opened = true
        transferStarted(dataSpec)
        return C.LENGTH_UNSET.toLong()
    }

    override fun read(target: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        while (readPosition >= readEnd) {
            val current = socket ?: return C.RESULT_END_OF_INPUT
            try {
                packet.setData(buffer, 0, MAX_PACKET_SIZE)
                current.receive(packet)
            } catch (e: SocketTimeoutException) {
                throw UdpDataSource.UdpDataSourceException(e, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)
            } catch (e: IOException) {
                throw UdpDataSource.UdpDataSourceException(e, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
            }
            val range = RtpPacket.payloadRange(buffer, packet.length) ?: continue // defektes Paket überspringen
            readPosition = range.first
            readEnd = range.last + 1
            bytesTransferred(packet.length)
        }
        val count = minOf(length, readEnd - readPosition)
        System.arraycopy(buffer, readPosition, target, offset, count)
        readPosition += count
        return count
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        uri = null
        readPosition = 0
        readEnd = 0
        val current = socket
        socket = null
        try {
            multicastGroup?.let { group -> (current as? MulticastSocket)?.leaveGroup(group, null) }
        } catch (_: IOException) {
            // Socket wird ohnehin geschlossen.
        }
        multicastGroup = null
        ssmReceiver?.close()
        ssmReceiver = null
        current?.close()
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    companion object {
        const val DEFAULT_SOCKET_TIMEOUT_MS = 8_000
        private const val MAX_PACKET_SIZE = 65_507

        fun handles(scheme: String?): Boolean = isUdpScheme(scheme)
    }
}
