package com.c0replayer.desktop

import com.c0replayer.desktop.app.CastMessage
import com.c0replayer.desktop.app.CastProto
import com.c0replayer.desktop.app.DesktopCast
import com.c0replayer.desktop.ui.PlaybackRequest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.InetAddress
import java.net.Socket
import java.nio.file.Files
import java.security.KeyStore
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** E2E: DesktopCast gegen einen nachgebauten CASTV2-Empfaenger auf 127.0.0.1 (selbstsigniertes Zertifikat). */
class CastReceiverTest {
    private data class Rec(val ns: String, val type: String, val dest: String, val json: JsonObject)

    private class FakeReceiver(private val server: SSLServerSocket) {
        val received = CopyOnWriteArrayList<Rec>()
        private val clients = CopyOnWriteArrayList<Socket>()
        @Volatile private var volume = 1f
        val port: Int get() = server.localPort

        fun start() {
            Thread({
                try {
                    while (!server.isClosed) {
                        val s = server.accept()
                        clients += s
                        Thread({ serve(s) }, "fake-cast-client").apply { isDaemon = true }.start()
                    }
                } catch (_: Exception) {
                }
            }, "fake-cast-accept").apply { isDaemon = true }.start()
        }

        fun stop() {
            runCatching { server.close() }
            clients.forEach { runCatching { it.close() } }
        }

        private fun serve(s: Socket) {
            try {
                val input = DataInputStream(s.getInputStream().buffered())
                val out = DataOutputStream(s.getOutputStream().buffered())
                fun reply(ns: String, dest: String, src: String, body: JsonObject) {
                    val bytes = CastProto.encode(CastMessage(src, dest, ns, body.toString()))
                    synchronized(out) {
                        out.writeInt(bytes.size)
                        out.write(bytes)
                        out.flush()
                    }
                }
                while (true) {
                    val len = input.readInt()
                    val buf = ByteArray(len)
                    input.readFully(buf)
                    val m = CastProto.decode(buf)
                    val json = Json.parseToJsonElement(m.payload).jsonObject
                    val type = json["type"]?.jsonPrimitive?.contentOrNull ?: ""
                    received += Rec(m.namespace, type, m.destination, json)
                    val rid = json["requestId"]?.jsonPrimitive?.intOrNull ?: 0
                    when {
                        m.namespace == NS_HEARTBEAT && type == "PING" ->
                            reply(NS_HEARTBEAT, m.source, m.destination, buildJsonObject { put("type", "PONG") })
                        m.namespace == NS_RECEIVER && type == "LAUNCH" ->
                            reply(NS_RECEIVER, m.source, "receiver-0", receiverStatus(rid, true))
                        m.namespace == NS_RECEIVER && type == "GET_STATUS" ->
                            reply(NS_RECEIVER, m.source, "receiver-0", receiverStatus(rid, true))
                        m.namespace == NS_RECEIVER && type == "SET_VOLUME" -> {
                            volume = json["volume"]?.jsonObject?.get("level")?.jsonPrimitive?.floatOrNull ?: volume
                            reply(NS_RECEIVER, m.source, "receiver-0", receiverStatus(rid, true))
                        }
                        m.namespace == NS_MEDIA && type == "LOAD" -> {
                            val id = json["media"]?.jsonObject?.get("contentId")?.jsonPrimitive?.contentOrNull ?: ""
                            reply(NS_MEDIA, m.source, "web-1", mediaStatus(rid, "PLAYING", id))
                        }
                        m.namespace == NS_MEDIA && type == "PAUSE" ->
                            reply(NS_MEDIA, m.source, "web-1", mediaStatus(rid, "PAUSED", null))
                        m.namespace == NS_MEDIA && type == "PLAY" ->
                            reply(NS_MEDIA, m.source, "web-1", mediaStatus(rid, "PLAYING", null))
                    }
                }
            } catch (_: Exception) {
                // Verbindungsende
            } finally {
                runCatching { s.close() }
            }
        }

        private fun receiverStatus(rid: Int, withApp: Boolean) = buildJsonObject {
            put("type", "RECEIVER_STATUS")
            put("requestId", rid)
            putJsonObject("status") {
                if (withApp) {
                    putJsonArray("applications") {
                        add(buildJsonObject {
                            put("appId", "CC1AD845")
                            put("transportId", "web-1")
                            put("sessionId", "s1")
                            put("displayName", "Default Media Receiver")
                        })
                    }
                }
                putJsonObject("volume") {
                    put("level", volume)
                    put("muted", false)
                }
            }
        }

        private fun mediaStatus(rid: Int, state: String, contentId: String?) = buildJsonObject {
            put("type", "MEDIA_STATUS")
            put("requestId", rid)
            put("status", buildJsonArray {
                add(buildJsonObject {
                    put("mediaSessionId", 1)
                    put("playerState", state)
                    if (contentId != null) putJsonObject("media") { put("contentId", contentId) }
                })
            })
        }
    }

    private fun createKeystore(dir: File): File {
        val exe = if (System.getProperty("os.name").lowercase().contains("win")) "keytool.exe" else "keytool"
        val keytool = File(File(System.getProperty("java.home"), "bin"), exe)
        if (!keytool.exists()) fail("keytool nicht gefunden: ${keytool.path} (JDK mit keytool erforderlich)")
        val ks = File(dir, "cast-test.p12")
        val p = ProcessBuilder(
            keytool.path, "-genkeypair", "-alias", "cast", "-keyalg", "RSA", "-keysize", "2048",
            "-validity", "2", "-dname", "CN=cast-test", "-storetype", "PKCS12",
            "-keystore", ks.path, "-storepass", PASSWORD, "-keypass", PASSWORD,
        ).redirectErrorStream(true).start()
        val output = p.inputStream.bufferedReader().readText()
        if (!p.waitFor(60, TimeUnit.SECONDS)) {
            p.destroyForcibly()
            fail("keytool Timeout")
        }
        if (p.exitValue() != 0 || !ks.exists()) fail("keytool fehlgeschlagen: $output")
        return ks
    }

    private fun await(timeoutMs: Long = 10_000, what: String, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (cond()) return
            Thread.sleep(50)
        }
        fail("Timeout: $what")
    }

    @Test
    fun castsToFakeReceiver() {
        val dir = Files.createTempDirectory("cast-e2e").toFile()
        var receiver: FakeReceiver? = null
        var cast: DesktopCast? = null
        try {
            val ks = createKeystore(dir)
            val store = KeyStore.getInstance("PKCS12")
            ks.inputStream().use { store.load(it, PASSWORD.toCharArray()) }
            val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            kmf.init(store, PASSWORD.toCharArray())
            val ctx = SSLContext.getInstance("TLS")
            ctx.init(kmf.keyManagers, null, null)
            val server = ctx.serverSocketFactory.createServerSocket(0, 10, InetAddress.getByName("127.0.0.1")) as SSLServerSocket
            val r = FakeReceiver(server)
            receiver = r
            r.start()

            val c = DesktopCast()
            cast = c
            c.addDeviceForTest("dev1", "Wohnzimmer", "127.0.0.1", r.port)
            assertEquals(listOf("Wohnzimmer"), c.state.value.devices.map { it.name })

            val req = PlaybackRequest(url = "http://example.invalid/film.mkv", title = "Testfilm", isLive = false)
            c.play("dev1", req)
            await(what = "verbunden/playing") { c.state.value.connected != null && c.state.value.playing }
            await(what = "LOAD empfangen") { r.received.any { it.type == "LOAD" } }

            val recs = r.received.toList()
            assertTrue(recs.any { it.ns == NS_CONNECTION && it.type == "CONNECT" && it.dest == "receiver-0" }, "CONNECT receiver-0")
            val launch = recs.firstOrNull { it.ns == NS_RECEIVER && it.type == "LAUNCH" }
            assertNotNull(launch, "LAUNCH")
            assertEquals("CC1AD845", launch.json["appId"]?.jsonPrimitive?.contentOrNull)
            assertTrue(recs.any { it.ns == NS_CONNECTION && it.type == "CONNECT" && it.dest == "web-1" }, "CONNECT web-1")
            val load = recs.first { it.type == "LOAD" }
            assertEquals(NS_MEDIA, load.ns)
            assertEquals("web-1", load.dest)
            val media = load.json["media"]?.jsonObject
            assertNotNull(media)
            assertEquals("http://example.invalid/film.mkv", media["contentId"]?.jsonPrimitive?.contentOrNull)
            assertEquals(DesktopCast.contentTypeFor(req), media["contentType"]?.jsonPrimitive?.contentOrNull)
            assertEquals("video/x-matroska", media["contentType"]?.jsonPrimitive?.contentOrNull)

            // mediaSessionId kommt asynchron aus MEDIA_STATUS; Befehle ggf. wiederholen.
            await(timeoutMs = 10_000, what = "PAUSE") {
                c.pause()
                Thread.sleep(150)
                r.received.any { it.type == "PAUSE" }
            }
            await(what = "State pausiert") { !c.state.value.playing }
            val pause = r.received.first { it.type == "PAUSE" }
            assertEquals(1, pause.json["mediaSessionId"]?.jsonPrimitive?.intOrNull)

            c.resume()
            await(what = "PLAY") { r.received.any { it.ns == NS_MEDIA && it.type == "PLAY" } }
            await(what = "State playing") { c.state.value.playing }

            c.setVolume(0.3f)
            await(what = "SET_VOLUME") { r.received.any { it.type == "SET_VOLUME" } }
            val level = r.received.first { it.type == "SET_VOLUME" }
                .json["volume"]?.jsonObject?.get("level")?.jsonPrimitive?.floatOrNull
            assertNotNull(level)
            assertEquals(0.3f, level, 0.01f)
            await(what = "State volume") { kotlin.math.abs(c.state.value.volume - 0.3f) < 0.01f }

            c.stop()
            await(what = "CLOSE") { r.received.any { it.type == "CLOSE" } }
            await(what = "State getrennt") { c.state.value.connected == null }
            c.close()
            cast = null
        } finally {
            runCatching { cast?.close() }
            receiver?.stop()
            dir.deleteRecursively()
        }
    }

    private companion object {
        const val PASSWORD = "cast-test-pw"
        const val NS_CONNECTION = "urn:x-cast:com.google.cast.tp.connection"
        const val NS_HEARTBEAT = "urn:x-cast:com.google.cast.tp.heartbeat"
        const val NS_RECEIVER = "urn:x-cast:com.google.cast.receiver"
        const val NS_MEDIA = "urn:x-cast:com.google.cast.media"
    }
}
