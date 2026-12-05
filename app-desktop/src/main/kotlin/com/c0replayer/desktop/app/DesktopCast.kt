package com.c0replayer.desktop.app

import com.c0replayer.core.model.UserAgents
import com.c0replayer.core.network.cast.HeaderRelay
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.ui.PlaybackRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceListener

data class CastDevice(val id: String, val name: String)

data class CastState(
    val devices: List<CastDevice> = emptyList(),
    val scanning: Boolean = false,
    val connected: CastDevice? = null,
    val playing: Boolean = false,
    val title: String? = null,
    val volume: Float = 1f,
    val error: String? = null,
)

/**
 * Google Cast vom Desktop (mDNS-Suche per JmDNS, Default Media Receiver) über ein eigenes, schlankes CASTV2.
 * Spielt nur per HTTP(S) erreichbare, bereits aufgelöste URLs ab; kein DRM.
 */
class DesktopCast : AutoCloseable {
    private data class Found(val device: CastDevice, val host: String, val port: Int)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val found = ConcurrentHashMap<String, Found>()
    private val _state = MutableStateFlow(CastState())
    val state: StateFlow<CastState> = _state.asStateFlow()

    private val lock = Any()
    private var mdns: List<JmDNS> = emptyList()
    private var discoveryActive = false

    @Volatile private var conn: CastV2Connection? = null
    @Volatile private var transportId: String? = null
    @Volatile private var sessionId: String? = null
    @Volatile private var mediaSessionId: Int? = null
    @Volatile private var pendingTransport: CompletableDeferred<String>? = null
    private var heartbeat: Job? = null
    private var watchdog: Job? = null

    /** Header-Relay fuer Streams mit User-Agent-/Referrer-Pflicht; nur waehrend einer Cast-Sitzung aktiv. */
    private val relay = HeaderRelay()
    private val requestIds = AtomicInteger(1)

    private val serviceListener = object : ServiceListener {
        override fun serviceAdded(event: ServiceEvent) {
            event.dns.requestServiceInfo(event.type, event.name, true)
        }

        override fun serviceRemoved(event: ServiceEvent) {
            val key = found.entries.firstOrNull { it.value.device.name == nameOf(event) }?.key
            if (key != null) {
                found.remove(key)
                publishDevices()
            }
        }

        override fun serviceResolved(event: ServiceEvent) {
            val info = event.info ?: return
            val addr = info.inet4Addresses.firstOrNull() ?: info.inetAddresses.firstOrNull() ?: return
            val host = addr.hostAddress ?: return
            val id = "$host:${info.port}"
            val name = info.getPropertyString("fn")?.takeIf { it.isNotBlank() } ?: info.name ?: id
            found[id] = Found(CastDevice(id, name), host, info.port)
            publishDevices()
        }

        private fun nameOf(e: ServiceEvent): String = e.info?.getPropertyString("fn") ?: e.name
    }

    private fun publishDevices() {
        val list = found.values.map { it.device }.sortedBy { it.name.lowercase() }
        _state.update { it.copy(devices = list) }
    }

    /** Nur für Tests: nimmt ein Gerät wie einen mDNS-Fund auf. */
    internal fun addDeviceForTest(id: String, name: String, host: String, port: Int) {
        found[id] = Found(CastDevice(id, name), host, port)
        publishDevices()
    }

    private fun localAddresses():List<InetAddress> = try {
        NetworkInterface.getNetworkInterfaces().asSequence()
            .filter { runCatching { it.isUp && !it.isLoopback && it.supportsMulticast() }.getOrDefault(false) }
            .flatMap { it.inetAddresses.asSequence() }
            .filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress }
            .toList()
    } catch (_: Exception) {
        emptyList()
    }

    /** Startet die Geräte-Suche (idempotent). */
    fun startDiscovery() {
        _state.update { it.copy(scanning = true, error = null) }
        scope.launch {
            try {
                synchronized(lock) {
                    if (discoveryActive) return@launch
                    val instances = mutableListOf<JmDNS>()
                    for (a in localAddresses()) {
                        runCatching { JmDNS.create(a) }.getOrNull()?.let { instances += it }
                    }
                    if (instances.isEmpty()) instances += JmDNS.create()
                    instances.forEach { it.addServiceListener(SERVICE_TYPE, serviceListener) }
                    mdns = instances
                    discoveryActive = true
                }
            } catch (e: Exception) {
                _state.update { it.copy(scanning = false, error = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    fun stopDiscovery() {
        scope.launch {
            shutdownMdns()
            _state.update { it.copy(scanning = false) }
        }
    }

    private fun shutdownMdns() {
        val list = synchronized(lock) {
            val l = mdns
            mdns = emptyList()
            discoveryActive = false
            l
        }
        for (m in list) {
            try {
                m.removeServiceListener(SERVICE_TYPE, serviceListener)
                m.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun obj(type: String, withId: Boolean = true, extra: (kotlinx.serialization.json.JsonObjectBuilder.() -> Unit)? = null) =
        buildJsonObject {
            put("type", type)
            if (withId) put("requestId", requestIds.getAndIncrement())
            extra?.invoke(this)
        }

    private fun handleMessage(c: CastV2Connection, m: CastMessage) {
        if (c !== conn && conn != null) return
        val json = CastV2Connection.parse(m.payload) ?: return
        val type = json["type"]?.jsonPrimitive?.contentOrNull
        when (m.namespace) {
            NS_HEARTBEAT -> if (type == "PING") {
                runCatching { c.send(NS_HEARTBEAT, m.source, obj("PONG", withId = false)) }
            }
            NS_RECEIVER -> if (type == "RECEIVER_STATUS") {
                val status = json["status"] as? JsonObject ?: return
                val app = (status["applications"] as? JsonArray)
                    ?.mapNotNull { it as? JsonObject }
                    ?.firstOrNull { it["appId"]?.jsonPrimitive?.contentOrNull == APP_ID }
                if (app != null) {
                    sessionId = app["sessionId"]?.jsonPrimitive?.contentOrNull
                    app["transportId"]?.jsonPrimitive?.contentOrNull?.let { pendingTransport?.complete(it) }
                }
                (status["volume"] as? JsonObject)?.get("level")?.jsonPrimitive?.floatOrNull?.let { v ->
                    _state.update { it.copy(volume = v) }
                }
            } else if (type == "LAUNCH_ERROR") {
                pendingTransport?.completeExceptionally(IllegalStateException("Cast-App konnte nicht gestartet werden"))
            }
            NS_MEDIA -> when (type) {
                "MEDIA_STATUS" -> {
                    val st = (json["status"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return
                    st["mediaSessionId"]?.jsonPrimitive?.intOrNull?.let { mediaSessionId = it }
                    when (st["playerState"]?.jsonPrimitive?.contentOrNull) {
                        "PLAYING", "BUFFERING" -> _state.update { it.copy(playing = true) }
                        "PAUSED" -> _state.update { it.copy(playing = false) }
                        "IDLE" -> _state.update { it.copy(playing = false) }
                    }
                }
                "LOAD_FAILED", "INVALID_REQUEST", "LOAD_CANCELLED" ->
                    _state.update { it.copy(playing = false, error = type) }
            }
        }
    }

    /** Verbindet mit [deviceId] und startet [request] (URL muss für das Gerät erreichbar sein). */
    fun play(deviceId: String, request: PlaybackRequest, onStarted: () -> Unit = {}) {
        val device = found[deviceId] ?: return
        scope.launch {
            try {
                disconnectActive()
                var contentId = request.url
                if (HeaderRelay.needsRelay(request.userAgent, request.referrer, MpvPlayer.DEFAULT_USER_AGENT)) {
                    val relayUrl = if (relay.start()) {
                        relay.register(request.url, UserAgents.first(request.userAgent), request.referrer)
                    } else {
                        null
                    }
                    if (relayUrl == null) {
                        relay.stop()
                        _state.update { it.copy(error = ERROR_RELAY_NO_LAN) }
                        return@launch
                    }
                    contentId = relayUrl
                }
                val deferred = CompletableDeferred<String>()
                pendingTransport = deferred
                var self: CastV2Connection? = null
                val c = CastV2Connection(
                    device.host, device.port,
                    onMessage = { m -> self?.let { handleMessage(it, m) } },
                    onClosed = { reason ->
                        if (conn === self) {
                            conn = null
                            heartbeat?.cancel()
                            watchdog?.cancel()
                            relay.stop()
                            _state.update {
                                it.copy(connected = null, playing = false, title = null, error = reason ?: it.error)
                            }
                        }
                    },
                )
                self = c
                conn = c
                c.connect()
                c.send(NS_CONNECTION, RECEIVER, obj("CONNECT", withId = false))
                heartbeat = scope.launch {
                    while (isActive) {
                        runCatching { c.send(NS_HEARTBEAT, RECEIVER, obj("PING", withId = false)) }
                        delay(5000)
                    }
                }
                c.send(NS_RECEIVER, RECEIVER, obj("LAUNCH") { put("appId", APP_ID) })
                val transport = withTimeout(15000) { deferred.await() }
                transportId = transport
                c.send(NS_CONNECTION, transport, obj("CONNECT", withId = false))
                c.send(NS_MEDIA, transport, obj("LOAD") {
                    put("autoplay", true)
                    put("currentTime", 0)
                    putJsonObject("media") {
                        put("contentId", contentId)
                        put("contentType", contentTypeFor(request))
                        put("streamType", if (request.isLive) "LIVE" else "BUFFERED")
                        putJsonObject("metadata") {
                            put("metadataType", 0)
                            put("title", request.title)
                        }
                    }
                })
                _state.update {
                    it.copy(
                        connected = device.device,
                        playing = true,
                        title = request.title,
                        error = null,
                    )
                }
                if (contentId != request.url) {
                    // Erreicht den Empfaenger das Relay nicht (typisch: Firewall blockiert eingehende Verbindungen),
                    // bleibt der Abrufzaehler bei 0.
                    watchdog = scope.launch {
                        delay(RELAY_CHECK_MS)
                        if (relay.isRunning && relay.requestCount == 0) {
                            _state.update { it.copy(playing = false, error = ERROR_RELAY_FIREWALL) }
                        }
                    }
                }
                onStarted()
            } catch (e: Exception) {
                disconnectActive()
                _state.update { it.copy(error = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    fun pause() = withActive { c ->
        mediaCommand(c, "PAUSE")
        _state.update { s -> s.copy(playing = false) }
    }

    fun resume() = withActive { c ->
        mediaCommand(c, "PLAY")
        _state.update { s -> s.copy(playing = true) }
    }

    fun setVolume(level: Float) = withActive { c ->
        val v = level.coerceIn(0f, 1f)
        c.send(NS_RECEIVER, RECEIVER, obj("SET_VOLUME") { putJsonObject("volume") { put("level", v) } })
        _state.update { s -> s.copy(volume = v) }
    }

    fun stop() {
        scope.launch {
            disconnectActive()
            _state.update { it.copy(connected = null, playing = false, title = null) }
        }
    }

    private fun mediaCommand(c: CastV2Connection, type: String) {
        val t = transportId ?: return
        val ms = mediaSessionId ?: return
        c.send(NS_MEDIA, t, obj(type) { put("mediaSessionId", ms) })
    }

    private fun withActive(block: (CastV2Connection) -> Unit) {
        val c = conn ?: return
        scope.launch {
            try {
                block(c)
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    private fun disconnectActive() {
        watchdog?.cancel()
        watchdog = null
        relay.stop()
        val c = conn ?: return
        conn = null
        heartbeat?.cancel()
        heartbeat = null
        pendingTransport = null
        try {
            sessionId?.let { sid ->
                c.send(NS_RECEIVER, RECEIVER, obj("STOP") { put("sessionId", sid) })
            }
            transportId?.let { c.send(NS_CONNECTION, it, obj("CLOSE", withId = false)) }
            c.send(NS_CONNECTION, RECEIVER, obj("CLOSE", withId = false))
        } catch (_: Exception) {
        }
        c.closeQuietly()
        transportId = null
        sessionId = null
        mediaSessionId = null
    }

    override fun close() {
        disconnectActive()
        shutdownMdns()
        scope.cancel()
    }

    companion object {
        /** Default Media Receiver. */
        const val APP_ID = "CC1AD845"

        /** Fehlerschluessel in [CastState.error]; die UI uebersetzt sie (DE/EN). */
        const val ERROR_RELAY_NO_LAN = "relay:no-lan"
        const val ERROR_RELAY_FIREWALL = "relay:firewall"
        private const val RELAY_CHECK_MS = 20_000L
        private const val SERVICE_TYPE = "_googlecast._tcp.local."
        private const val RECEIVER = "receiver-0"
        private const val NS_CONNECTION = "urn:x-cast:com.google.cast.tp.connection"
        private const val NS_HEARTBEAT = "urn:x-cast:com.google.cast.tp.heartbeat"
        private const val NS_RECEIVER = "urn:x-cast:com.google.cast.receiver"
        private const val NS_MEDIA = "urn:x-cast:com.google.cast.media"

        fun contentTypeFor(request: PlaybackRequest): String {
            val path = request.url.substringBefore('?').lowercase()
            return when {
                path.endsWith(".m3u8") -> "application/x-mpegURL"
                path.endsWith(".mpd") -> "application/dash+xml"
                path.endsWith(".mkv") -> "video/x-matroska"
                path.endsWith(".webm") -> "video/webm"
                path.endsWith(".mp4") || path.endsWith(".m4v") -> "video/mp4"
                request.isLive -> "video/mp2t"
                else -> "video/mp4"
            }
        }
    }
}
