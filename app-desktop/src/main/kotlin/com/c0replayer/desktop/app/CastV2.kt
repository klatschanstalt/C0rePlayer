package com.c0replayer.desktop.app

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

/** Eingehende CastMessage (nur String-Payloads). */
internal data class CastMessage(
    val source: String,
    val destination: String,
    val namespace: String,
    val payload: String,
)

/** Minimaler handgeschriebener Protobuf-Codec für `CastMessage` (CASTV2). */
internal object CastProto {
    private fun ByteArrayOutputStream.varint(value: Int) {
        var v = value
        while (v and 0x7F.inv() != 0) {
            write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        write(v)
    }

    private fun ByteArrayOutputStream.str(field: Int, s: String) {
        val b = s.toByteArray(Charsets.UTF_8)
        write((field shl 3) or 2)
        varint(b.size)
        write(b)
    }

    fun encode(msg: CastMessage): ByteArray {
        val o = ByteArrayOutputStream()
        o.write(0x08); o.varint(0) // protocol_version = CASTV2_1_0
        o.str(2, msg.source)
        o.str(3, msg.destination)
        o.str(4, msg.namespace)
        o.write(0x28); o.varint(0) // payload_type = STRING
        o.str(6, msg.payload)
        return o.toByteArray()
    }

    fun decode(data: ByteArray): CastMessage {
        var pos = 0
        fun readVarint(): Long {
            var result = 0L
            var shift = 0
            while (true) {
                require(pos < data.size && shift < 64) { "Ungueltiges Protobuf" }
                val b = data[pos++].toInt()
                result = result or ((b and 0x7F).toLong() shl shift)
                if (b and 0x80 == 0) return result
                shift += 7
            }
        }
        var src = ""
        var dst = ""
        var ns = ""
        var payload = ""
        while (pos < data.size) {
            val tag = readVarint().toInt()
            val field = tag ushr 3
            when (tag and 7) {
                0 -> readVarint()
                1 -> pos += 8
                5 -> pos += 4
                2 -> {
                    val len = readVarint().toInt()
                    require(len >= 0 && pos + len <= data.size) { "Ungueltige Laenge" }
                    val s = String(data, pos, len, Charsets.UTF_8)
                    pos += len
                    when (field) {
                        2 -> src = s
                        3 -> dst = s
                        4 -> ns = s
                        6 -> payload = s
                    }
                }
                else -> error("Unbekannter Wire-Type")
            }
        }
        return CastMessage(src, dst, ns, payload)
    }
}

/** TLS-Verbindung zu einem Cast-Gerät (Vertrauen nur für diese Verbindung, kein globaler TrustManager). */
internal class CastV2Connection(
    private val host: String,
    private val port: Int,
    private val onMessage: (CastMessage) -> Unit,
    private val onClosed: (String?) -> Unit,
) {
    private var socket: SSLSocket? = null
    private var out: DataOutputStream? = null
    @Volatile private var closed = false

    fun connect() {
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(null, arrayOf(trustAll), SecureRandom())
        val s = ctx.socketFactory.createSocket() as SSLSocket
        try {
            s.connect(InetSocketAddress(host, port), 5000)
            s.soTimeout = 5000
            s.startHandshake()
            s.soTimeout = 20000
        } catch (e: Exception) {
            runCatching { s.close() }
            throw e
        }
        socket = s
        out = DataOutputStream(s.getOutputStream().buffered())
        val input = DataInputStream(s.getInputStream().buffered())
        Thread({
            var reason: String? = null
            try {
                while (!closed) {
                    val len = input.readInt()
                    if (len <= 0 || len > 1 shl 20) throw java.io.IOException("Ungueltige Nachricht")
                    val buf = ByteArray(len)
                    input.readFully(buf)
                    onMessage(CastProto.decode(buf))
                }
            } catch (e: Exception) {
                if (!closed) reason = e.message ?: e.javaClass.simpleName
            } finally {
                val wasClosed = closed
                closeQuietly()
                if (!wasClosed) onClosed(reason)
            }
        }, "cast-v2-reader").apply { isDaemon = true }.start()
    }

    @Synchronized
    fun send(namespace: String, destination: String, payload: JsonObject, source: String = "sender-0") {
        val o = out ?: error("Nicht verbunden")
        val bytes = CastProto.encode(CastMessage(source, destination, namespace, payload.toString()))
        o.writeInt(bytes.size)
        o.write(bytes)
        o.flush()
    }

    fun closeQuietly() {
        closed = true
        runCatching { socket?.close() }
    }

    companion object {
        val json = Json { ignoreUnknownKeys = true }
        fun parse(payload: String): JsonObject? =
            runCatching { json.parseToJsonElement(payload).jsonObject }.getOrNull()
    }
}
