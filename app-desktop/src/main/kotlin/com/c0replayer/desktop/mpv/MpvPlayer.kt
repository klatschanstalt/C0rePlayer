package com.c0replayer.desktop.mpv

import com.c0replayer.core.common.crash.SensitiveDataRedactor
import com.c0replayer.core.model.UserAgents
import com.sun.jna.Pointer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Wie das Video auf den Bildschirm kommt. */
enum class RenderMode {
    /** libmpv rendert per Software-Render-API in eine Skia-Bitmap; Compose-Overlays liegen direkt über dem Bild. */
    Software,

    /** libmpv rendert selbst (GPU, D3D11 unter Windows) in ein eingebettetes natives Fenster (`wid`). */
    Native,
}

data class PlayerState(
    val loaded: Boolean = false,
    val buffering: Boolean = false,
    val paused: Boolean = false,
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val volume: Int = 100,
    val title: String? = null,
    val videoSize: String? = null,
    val hwdec: String? = null,
    val fps: String? = null,
    val droppedFrames: Int = 0,
    /** Die gewählte Video-Ausgabe ließ sich nicht initialisieren (z. B. GPU-Ausgabe ohne nutzbaren Treiber). */
    val videoOutputFailed: Boolean = false,
    val audioTrack: String? = null,
    val subtitleTrack: String? = null,
    val error: String? = null,
    /** mpv pausiert wegen leerem Cache (paused-for-cache). */
    val pausedForCache: Boolean = false,
    /** Dateiende erreicht (eof-reached), kein Fehler. */
    val eof: Boolean = false,
    /** Mindestens eine Videospur aktiv (false bei Audio-only). */
    val hasVideo: Boolean = true,
    /** Zählt END_FILE-Ereignisse mit Fehler (für den Watchdog). */
    val errorSeq: Int = 0,
    /** mpv-Fehlercode des letzten END_FILE mit Fehler (0 = keiner). */
    val errorCode: Int = 0,
)

/**
 * Ein libmpv-Player. Alle mpv-Befehle laufen auf einem eigenen Thread (nie auf dem UI-Thread); Zustand wird
 * per Polling als [StateFlow] bereitgestellt. Bei [RenderMode.Native] muss [windowId] (HWND/X11-Fenster) vor
 * dem Erzeugen feststehen.
 */
class MpvPlayer(
    private val lib: LibMpv,
    val mode: RenderMode,
    windowId: Long? = null,
    audioOutput: String? = null,
    /** Multi-View-Slots 1-3: weniger Decoder-Threads. */
    private val lowResource: Boolean = false,
) : AutoCloseable {
    private val handle: Pointer = run {
        PlayerRegistry.register()
        try {
            if (mode == RenderMode.Native) X11ErrorHandler.capture()
            LibMpv.ensureCNumericLocale()
            lib.mpv_create() ?: throw IllegalStateException("libmpv could not be started (mpv_create failed)")
        } catch (t: Throwable) {
            PlayerRegistry.unregister()
            throw t
        }
    }
    private val closed = AtomicBoolean(false)

    /** Einziger Thread, der mpv-Befehle und -Eigenschaften ausfuehrt; wird in [close] vor dem Zerstoeren geleert. */
    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "mpv-commands").apply { isDaemon = true } }
    private val scope = CoroutineScope(SupervisorJob() + executor.asCoroutineDispatcher())
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    /** Nur bei [RenderMode.Software] gesetzt. */
    val softwareRenderer: SoftwareRenderer?

    private val eventThread: Thread
    private val recentLog = ArrayDeque<String>()

    /** Letzte mpv-Logzeilen (Diagnose für Support und Tests). */
    fun recentLog(): List<String> = synchronized(recentLog) { recentLog.toList() }

    init {
        val renderer = try {
            configure(windowId, audioOutput)
            check(lib.mpv_initialize(handle) >= 0) { "mpv_initialize failed" }
            lib.mpv_request_log_messages(handle, System.getProperty("c0re.mpvLog", "error"))
            if (mode == RenderMode.Software) SoftwareRenderer(lib, handle) else null
        } catch (t: Throwable) {
            closed.set(true)
            runCatching { lib.mpv_terminate_destroy(handle) }
            executor.shutdownNow()
            if (mode == RenderMode.Native) X11ErrorHandler.restore()
            PlayerRegistry.unregister()
            throw t
        }
        softwareRenderer = renderer
        eventThread = Thread(::eventLoop, "mpv-events").apply { isDaemon = true; start() }
        scope.launch { pollLoop() }
    }

    private fun configure(windowId: Long?, audioOutput: String?) {
        option("terminal", "no")
        option("config", "no")
        option("osc", "no")
        option("input-default-bindings", "no")
        option("input-vo-keyboard", "no")
        option("keep-open", "yes")
        option("idle", "yes")
        option("cache", "yes")
        option("demuxer-max-bytes", "64MiB")
        option("network-timeout", "30")
        option("user-agent", DEFAULT_USER_AGENT)
        option("audio-client-name", "C0rePlayer")
        audioOutput?.let { option("ao", it) }
        when (mode) {
            RenderMode.Software -> {
                option("vo", "libmpv")
                option("hwdec", "auto-copy-safe")
                // Nur Farbkonvertierung auf der CPU, schnelle Pfade; Skalieren übernimmt Skia (GPU).
                option("sws-fast", "yes")
                option("zimg-fast", "yes")
                option("sws-scaler", "fast-bilinear")
            }
            RenderMode.Native -> {
                requireNotNull(windowId) { "windowId required for native rendering" }
                option("wid", windowId.toString())
                option("vo", "gpu-next,gpu")
                // Notfalls auch Software-OpenGL (VMs, fehlende Treiber, Remote-Desktop); Hardware bleibt bevorzugt.
                option("gpu-sw", "yes")
                // Übersetzte Shader dauerhaft zwischenspeichern: auf Software-Adaptern (WARP, llvmpipe) kostet die
                // Übersetzung beim ersten Start mehrere Sekunden, danach entfällt sie.
                runCatching { com.c0replayer.desktop.app.AppDirs.shaderCache.absolutePath }
                    .onSuccess { option("gpu-shader-cache-dir", it) }
                option("hwdec", "auto-safe")
                // mpv blendet den Zeiger über seinem eigenen Fenster nach 5 s Ruhe aus (auch außerhalb des Vollbilds).
                option("cursor-autohide", "5000")
                option("cursor-autohide-fs-only", "no")
            }
        }
        if (lowResource) option("vd-lavc-threads", "2")
        if (MpvUserDefaults.smartReconnect) option("stream-lavf-o", MpvUserDefaults.NETWORK_RECONNECT_OPTIONS)
        // Nutzer-Einstellungen (Sprachen, Untertitelstil, Decoder, Puffer) überschreiben die Standardwerte.
        MpvUserDefaults.options.forEach { (name, value) ->
            // Im Software-Modus bleibt die Ausgabe `libmpv` (ein Profil darf `vo` nur für das native Fenster ändern).
            if (name == "vo" && mode == RenderMode.Software) return@forEach
            option(name, if (name == "hwdec") hwdecFor(mode, value) else value)
        }
    }

    /**
     * Lädt [url]. [userAgent]/[referrer] gelten für diese und folgende HTTP-Anfragen (wie die Header der
     * Android-Wiedergabe); [startSec] > 0 setzt die Wiedergabe dort fort.
     */
    fun load(url: String, userAgent: String? = null, referrer: String? = null, startSec: Double = 0.0) {
        _state.update { it.copy(loaded = false, buffering = true, error = null, title = null) }
        synchronized(recentLog) { recentLog.clear() }
        if (closed.get()) return
        // [userAgent] ist die gespeicherte (ggf. mehrzeilige) Liste: erster Eintrag zuerst, bei Ladefehler der nächste.
        val agents = UserAgents.parse(userAgent)
        fallback = if (agents.size > 1) UserAgentFallback(url, referrer, startSec, agents, nextIndex = 1) else null
        scope.launch { startLoad(url, agents.firstOrNull(), referrer, startSec) }
    }

    /** Läuft auf dem Befehls-Thread. */
    private fun startLoad(url: String, userAgent: String?, referrer: String?, startSec: Double) {
        lib.mpv_set_property_string(handle, "user-agent", userAgent ?: DEFAULT_USER_AGENT)
        lib.mpv_set_property_string(handle, "referrer", referrer.orEmpty())
        // Startposition als Eigenschaft statt loadfile-Option: der Index-Parameter von loadfile existiert erst ab
        // mpv 0.38 (Ubuntu 24.04 hat 0.37, Ubuntu 22.04 0.34); "start" gilt für die nächste Datei, "none" setzt zurück.
        lib.mpv_set_property_string(handle, "start", if (startSec > 1) "%.1f".format(java.util.Locale.ROOT, startSec) else "none")
        // Heruntergeladenes HLS mit separater Audiospur (<name>.audio.ts|mp4): als externe Audiodatei laden; sonst leeren.
        val audio = com.c0replayer.desktop.app.HlsSidecar.audioFor(java.io.File(url))
        lib.mpv_set_property_string(handle, "audio-files", audio?.absolutePath.orEmpty())
        val result = lib.mpv_command(handle, arrayOf("loadfile", com.c0replayer.core.model.MulticastUrl.toFfmpegUrl(url), "replace", null))
        if (result < 0) _state.update { it.copy(buffering = false, error = sanitize(lib.mpv_error_string(result))) }
    }

    /** Offene User-Agent-Fallback-Kette des laufenden Ladevorgangs (nur bis zum ersten erfolgreichen Laden). */
    private class UserAgentFallback(val url: String, val referrer: String?, val startSec: Double, val agents: List<String>, val nextIndex: Int)

    @Volatile
    private var fallback: UserAgentFallback? = null

    /** Versucht nach einem Ladefehler den nächsten User-Agent; `true`, wenn ein weiterer Versuch gestartet wurde. */
    private fun retryWithNextUserAgent(): Boolean {
        val current = fallback ?: return false
        if (current.nextIndex >= current.agents.size) {
            fallback = null
            return false
        }
        fallback = UserAgentFallback(current.url, current.referrer, current.startSec, current.agents, current.nextIndex + 1)
        scope.launch { if (!closed.get()) startLoad(current.url, current.agents[current.nextIndex], current.referrer, current.startSec) }
        return true
    }

    fun togglePause() = command("cycle", "pause")
    fun seekRelative(seconds: Int) = command("seek", seconds.toString(), "relative")
    fun seekAbsolute(seconds: Double) = command("seek", "%.3f".format(java.util.Locale.ROOT, seconds), "absolute")
    fun changeVolume(delta: Int) = command("add", "volume", delta.toString())
    fun cycleAudio() = command("cycle", "aid")
    fun cycleSubtitles() = command("cycle", "sid")
    fun stop() = command("stop")

    /** Wählt eine Spur (`aid`/`sid`); `null` schaltet sie ab. */
    fun selectTrack(property: String, id: Int?) = setProperty(property, id?.toString() ?: "no")

    /** Lädt eine externe Untertiteldatei und wählt sie aus (`sub-add … select`). */
    fun addSubtitleFile(path: String) = command("sub-add", path, "select")

    /** Verschiebt den Untertitel um [deltaSeconds] (`add sub-delay`). */
    fun adjustSubtitleDelay(deltaSeconds: Double) = command("add", "sub-delay", "%.2f".format(java.util.Locale.ROOT, deltaSeconds))

    /** Setzt den Untertitel-Versatz zurück. */
    fun resetSubtitleDelay() = setProperty("sub-delay", "0")

    /** Setzt eine mpv-Eigenschaft (z. B. `stream-record` für Aufnahmen, `mute`), asynchron auf dem Befehls-Thread. */
    fun setProperty(name: String, value: String) {
        if (closed.get()) return
        scope.launch { if (!closed.get()) lib.mpv_set_property_string(handle, name, value) }
    }

    /**
     * Liest eine mpv-Eigenschaft (läuft auf dem Befehls-Thread, wartet max. 1 s; `null`, wenn nicht verfügbar oder
     * geschlossen). Nicht auf dem UI-Thread aufrufen.
     */
    fun getProperty(name: String): String? {
        if (closed.get()) return null
        return try {
            executor.submit(Callable { if (closed.get()) null else property(name) }).get(PROPERTY_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (_: Throwable) {
            null
        }
    }

    private fun command(vararg args: String) {
        if (closed.get()) return
        scope.launch {
            if (!closed.get()) {
                val result = lib.mpv_command(handle, arrayOf(*args, null))
                if (result < 0) _state.update { it.copy(error = sanitize(lib.mpv_error_string(result))) }
            }
        }
    }

    private fun option(name: String, value: String) {
        lib.mpv_set_option_string(handle, name, value)
    }

    private fun property(name: String): String? = lib.takeString(lib.mpv_get_property_string(handle, name))

    private suspend fun pollLoop() {
        while (scope.isActive && !closed.get()) {
            softwareRenderer?.let { renderer ->
                val w = property("video-params/dw")?.toIntOrNull()
                val h = property("video-params/dh")?.toIntOrNull()
                if (w != null && h != null && w > 0 && h > 0) {
                    // Auf höchstens 1080p verkleinern (Seitenverhältnis bleibt).
                    val scale = minOf(1.0, 1920.0 / w, 1080.0 / h)
                    renderer.setVideoSize((w * scale).toInt() and 1.inv(), (h * scale).toInt() and 1.inv())
                }
            }
            _state.update {
                it.copy(
                    paused = property("pause") == "yes",
                    buffering = property("paused-for-cache") == "yes" || (!it.loaded && it.error == null && it.buffering),
                    positionSec = property("time-pos")?.toDoubleOrNull() ?: 0.0,
                    durationSec = property("duration")?.toDoubleOrNull() ?: 0.0,
                    volume = property("volume")?.toDoubleOrNull()?.toInt() ?: it.volume,
                    title = property("media-title") ?: it.title,
                    videoSize = property("video-params/w")?.let { w -> "${w}×${property("video-params/h")}" },
                    hwdec = property("hwdec-current"),
                    droppedFrames = (property("frame-drop-count")?.toIntOrNull() ?: 0) +
                        (property("decoder-frame-drop-count")?.toIntOrNull() ?: 0),
                    fps = property("estimated-vf-fps")?.toDoubleOrNull()?.let { f -> "%.1f".format(java.util.Locale.ROOT, f) },
                    pausedForCache = property("paused-for-cache") == "yes",
                    eof = property("eof-reached") == "yes",
                    hasVideo = property("vid").let { v -> v != null && v != "no" },
                    audioTrack = property("current-tracks/audio/lang") ?: property("aid"),
                    subtitleTrack = property("current-tracks/sub/lang") ?: property("sid"),
                )
            }
            delay(POLL_INTERVAL_MS)
        }
    }

    private fun eventLoop() {
        while (!closed.get()) {
            val event = lib.mpv_wait_event(handle, -1.0) ?: continue
            when (event.getInt(0)) {
                LibMpv.EVENT_NONE -> Unit
                LibMpv.EVENT_SHUTDOWN -> return
                LibMpv.EVENT_FILE_LOADED -> {
                    fallback = null
                    _state.update { it.copy(loaded = true, buffering = false, error = null) }
                }
                LibMpv.EVENT_PLAYBACK_RESTART -> _state.update { it.copy(buffering = false) }
                LibMpv.EVENT_END_FILE -> event.getPointer(EVENT_DATA_OFFSET)?.let { data ->
                    if (data.getInt(0) == LibMpv.END_FILE_REASON_ERROR && !retryWithNextUserAgent()) {
                        val code = data.getInt(4)
                        val message = sanitize(lib.mpv_error_string(code))
                        _state.update { it.copy(loaded = false, buffering = false, error = message, errorSeq = it.errorSeq + 1, errorCode = code) }
                    }
                }
                LibMpv.EVENT_LOG_MESSAGE -> event.getPointer(EVENT_DATA_OFFSET)?.let { data ->
                    val prefix = data.getPointer(0)?.getString(0, "UTF-8").orEmpty()
                    val level = data.getPointer(8)?.getString(0, "UTF-8").orEmpty()
                    val text = data.getPointer(16)?.getString(0, "UTF-8")?.trim()
                    if (!text.isNullOrEmpty()) {
                        synchronized(recentLog) {
                            recentLog.addLast(sanitize("[$level] $prefix: $text"))
                            while (recentLog.size > MAX_LOG_LINES) recentLog.removeFirst()
                        }
                        // Nur echte Wiedergabefehler anzeigen; Fehlversuche beim Durchprobieren der Hardware-Decoder
                        // (z. B. "Cannot load libcuda.so.1" ohne NVIDIA-Treiber) sind harmlos.
                        if ((level == "error" || level == "fatal") && isUserFacing(prefix, text)) {
                            _state.update { it.copy(error = sanitize(text).take(MAX_ERROR_LENGTH)) }
                        }
                        if (level == "fatal" && "video_out" in text) _state.update { it.copy(videoOutputFailed = true) }
                    }
                }
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        scope.cancel()
        executor.shutdown() // queued Befehle prüfen `closed` und kehren sofort zurück
        if (!awaitIdle(CLOSE_WAIT_MS)) {
            // Ein Thread hängt noch in mpv: nicht unter ihm zerstören, sondern später im Hintergrund nachholen.
            Thread({
                awaitIdle(LATE_CLOSE_WAIT_MS)
                destroy()
            }, "mpv-late-close").apply { isDaemon = true; start() }
            return
        }
        destroy()
    }

    /** Weckt den Event-Thread wiederholt (mpv_wait_event kehrt nach mpv_wakeup zurück) und wartet auf Executor. */
    private fun awaitIdle(timeoutMs: Long): Boolean {
        val end = System.nanoTime() + timeoutMs * 1_000_000
        while (eventThread.isAlive && System.nanoTime() < end && Thread.currentThread() !== eventThread) {
            runCatching { lib.mpv_wakeup(handle) }
            eventThread.join(WAKEUP_INTERVAL_MS)
        }
        if (eventThread.isAlive && Thread.currentThread() !== eventThread) return false
        val left = ((end - System.nanoTime()) / 1_000_000).coerceAtLeast(100)
        return executor.awaitTermination(left, TimeUnit.MILLISECONDS)
    }

    private fun destroy() {
        try {
            softwareRenderer?.close()
            lib.mpv_terminate_destroy(handle)
            // libmpv setzt beim Beenden den tödlichen Xlib-Standardhandler – Javas Handler wieder einsetzen.
            if (mode == RenderMode.Native) X11ErrorHandler.restore()
        } finally {
            PlayerRegistry.unregister()
        }
    }

    companion object {
        /** Entfernt Zugangsdaten (URLs, Query-Token) aus mpv-Texten vor Anzeige/Speicherung. */
        internal fun sanitize(text: String?): String = SensitiveDataRedactor.redact(text.orEmpty())

        /** Logzeilen, die als Fehler angezeigt werden: nicht aus Decoder-/Hardware-Probes. */
        internal fun isUserFacing(prefix: String, text: String): Boolean {
            val p = prefix.lowercase()
            val t = text.lowercase()
            if (p.startsWith("vd") || p.startsWith("ffmpeg/video") || p.contains("hwdec") || p.startsWith("vo/")) return false
            return HWDEC_PROBE_HINTS.none { it in t }
        }

        // Ohne GPU (VM, CI-Runner) scheitert die Hardware-Initialisierung mit diesen Meldungen; mpv fällt danach selbst
        // auf Software-Dekodierung zurück (in der CI-Codec-Matrix belegt).
        private val HWDEC_PROBE_HINTS = listOf(
            "libcuda", "cuda", "nvdec", "vdpau", "vaapi", "vulkan", "drm", "d3d11va", "dxva2",
            "avhwframescontext", "hwframe", "hw_frames", "picture size 0x0", "libva", "vagetdrivernames",
        )
        const val DEFAULT_USER_AGENT = "C0rePlayer/2 (Windows)"
        private const val POLL_INTERVAL_MS = 250L
        private const val CLOSE_WAIT_MS = 3_000L
        private const val LATE_CLOSE_WAIT_MS = 60_000L
        private const val WAKEUP_INTERVAL_MS = 100L
        private const val PROPERTY_TIMEOUT_MS = 1_000L

        /** `mpv_event { int event_id; int error; uint64 reply_userdata; void* data; }` → data bei Offset 16. */
        private const val EVENT_DATA_OFFSET = 16L
        private const val MAX_ERROR_LENGTH = 300
        private const val MAX_LOG_LINES = 40
    }
}
