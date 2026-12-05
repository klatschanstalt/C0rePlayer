package com.c0replayer.desktop.ui

import com.c0replayer.desktop.mpv.MpvUserDefaults
import com.c0replayer.desktop.mpv.PlaybackWatchdog
import com.c0replayer.desktop.mpv.hwdecFor
import com.c0replayer.desktop.playback.AdaptivePlaybackPolicy
import com.c0replayer.desktop.playback.FailureClassifier
import com.c0replayer.desktop.playback.FailureSignal
import com.c0replayer.desktop.playback.FallbackOffer
import com.c0replayer.desktop.playback.PlaybackConfigStore
import com.c0replayer.desktop.playback.PolicyDecision
import com.c0replayer.desktop.mpv.WatchdogAction
import com.c0replayer.desktop.mpv.WatchdogInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.c0replayer.desktop.ui.player.*
import kotlinx.coroutines.flow.emptyFlow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import com.c0replayer.desktop.formatTime
import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.mpv.PlayerState
import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.mpv.SoftwareRenderer
import com.sun.jna.Native
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.component.GlassSlider
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import java.awt.Canvas
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

/** Was abgespielt werden soll – bereits aufgelöst (URL mit Zugangsdaten nur im Speicher). */
data class PlaybackRequest(
    val url: String,
    val title: String,
    val subtitle: String? = null,
    val isLive: Boolean,
    val userAgent: String? = null,
    val referrer: String? = null,
    val startPositionMs: Long = 0,
    /** Für „Weiterschauen“; `null` bei Live-TV. */
    val progress: ProgressTarget? = null,
)

/** Fortschrittsziel (Film/Episode) mit credential-freier URL für die Datenbank. */
data class ProgressTarget(
    val contentKey: String,
    val type: com.c0replayer.core.model.ProgressType,
    val itemId: Long,
    val posterUrl: String?,
    val persistentUrl: String,
)

/** Besitzt den aktiven libmpv-Player; ein Player pro Wiedergabe, beim Schließen freigegeben. */
class PlaybackController(
    val lib: Result<LibMpv>,
    private val configStore: Lazy<PlaybackConfigStore> = lazy { PlaybackConfigStore(java.io.File(com.c0replayer.desktop.app.AppDirs.data, "playback-config.txt")) },
) {
    var player: MpvPlayer? by mutableStateOf(null)
        private set
    val nativeCanvas: Canvas by lazy { Canvas().apply { background = java.awt.Color.BLACK } }

    /** Letzter Startfehler des Players (wird angezeigt, statt die App zu beenden). */
    var startError by mutableStateOf<String?>(null)
        private set

    /** Status „Verbindung wird wiederhergestellt (n/m)“, solange der Watchdog neu verbindet. */
    var reconnectStatus by mutableStateOf<String?>(null)
        private set

    /** Endzustand der adaptiven Wiedergabe (Diagnose, optional Angebot "externer Player"); `null` im Normalbetrieb. */
    var fallbackOffer by mutableStateOf<FallbackOffer?>(null)
        private set

    /** Die adaptive Kette verlangt den Wechsel von nativer GPU-Ausgabe auf die Software-Ausgabe (PlayerScreen setzt ihn um). */
    var softwareRenderRequested by mutableStateOf(false)
        private set

    private var policy: AdaptivePlaybackPolicy? = null
    private var policyRequest: PlaybackRequest? = null
    private var configSaved = false

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Vor dem Laden aufrufen: legt die Policy pro Stream-Start an (bei Moduswechsel derselben Anfrage bleibt sie
     * erhalten) und startet mit der gemerkten, zuvor erfolgreichen hwdec-Konfiguration dieses Streams.
     */
    fun prepare(p: MpvPlayer, request: PlaybackRequest) {
        val existing = policy?.takeIf { policyRequest == request }
        if (existing != null) {
            existing.onRenderModeChanged(p.mode)
            softwareRenderRequested = false
            p.setProperty("hwdec", hwdecFor(p.mode, existing.currentHwdec))
            return
        }
        fallbackOffer = null
        configSaved = false
        val raw = MpvUserDefaults.options["hwdec"] ?: if (p.mode == RenderMode.Native) "auto-safe" else "auto-copy-safe"
        val remembered = runCatching { configStore.value.get(request.url) }.getOrNull()
        val start = hwdecFor(p.mode, remembered ?: raw)
        policy = AdaptivePlaybackPolicy(start, p.mode)
        policyRequest = request
        if (remembered != null) p.setProperty("hwdec", start)
    }

    @Volatile
    private var closing: Job? = null

    /** Erzeugt den Player auf einem IO-Thread (nie im UI-Thread); die Fenster-ID wird vorher im UI-Thread geholt. */
    suspend fun start(mode: RenderMode): MpvPlayer? {
        val mpv = lib.getOrNull() ?: return null
        release()
        closing?.join()
        startError = null
        val windowId = if (mode == RenderMode.Native) {
            if (!nativeCanvas.isDisplayable) return null
            Native.getComponentID(nativeCanvas)
        } else {
            null
        }
        return try {
            val created = withContext(Dispatchers.IO + NonCancellable) { MpvPlayer(mpv, mode, windowId) }
            if (!currentCoroutineContext().isActive) {
                closeAsync(created)
                throw CancellationException("player start cancelled")
            }
            player = created
            created
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            startError = t.message ?: t::class.simpleName
            null
        }
    }

    private fun closeAsync(p: MpvPlayer): Job = ioScope.launch { runCatching { p.close() } }

    /** Gibt den Player frei, ohne den UI-Thread zu blockieren. */
    fun release() {
        val old = player ?: return
        player = null
        reconnectStatus = null
        closing = closeAsync(old)
    }

    /** Beendet die Wiedergabesitzung (Screen verlassen): adaptive Kette und Endzustand zurücksetzen. */
    fun endSession() {
        policy = null
        policyRequest = null
        fallbackOffer = null
        softwareRenderRequested = false
    }

    /** Gibt den Player synchron frei (nur beim Beenden der App, begrenzt durch die Close-Timeouts). */
    fun releaseBlocking() {
        val old = player
        player = null
        runCatching { runBlocking { closing?.join() } }
        old?.let { runCatching { it.close() } }
    }

    /**
     * Smart-Reconnect: ueberwacht [p] und lädt [request] bei Fehler/Stillstand mit Backoff neu (Live ohne Start,
     * VOD an der letzten Position). Laeuft, bis die Coroutine abgebrochen wird oder die Versuche erschoepft sind.
     */
    suspend fun watch(p: MpvPlayer, request: PlaybackRequest, texts: Texts) {
        val dog = PlaybackWatchdog(MpvUserDefaults.smartReconnect, MpvUserDefaults.maxReconnectAttempts)
        fun nowMs() = System.nanoTime() / 1_000_000
        dog.onLoadStarted(nowMs())
        var lastErrorSeq = p.state.value.errorSeq
        var lastGoodPos = request.startPositionMs / 1000.0
        var reloaded = false
        try {
            while (true) {
                delay(WATCHDOG_TICK_MS)
                val s = p.state.value
                if (s.positionSec > 0) lastGoodPos = s.positionSec
                val errored = s.errorSeq != lastErrorSeq
                lastErrorSeq = s.errorSeq
                val pol = policy
                if (pol != null && policyRequest == request) {
                    if (pol.steps > 0 && !configSaved && s.loaded && s.positionSec > 1.0) {
                        configSaved = true
                        runCatching { configStore.value.put(request.url, pol.currentHwdec) }
                    }
                    if (errored) {
                        val log = p.recentLog().takeLast(CLASSIFY_LOG_LINES)
                        val category = FailureClassifier.classify(
                            FailureSignal(
                                errorCode = s.errorCode,
                                logLines = log,
                                hwdecActive = pol.currentHwdec != "no",
                                videoOutputFailed = s.videoOutputFailed,
                            ),
                        )
                        when (val decision = pol.onFailure(category, log.lastOrNull())) {
                            PolicyDecision.Delegate -> Unit
                            is PolicyDecision.GiveUp -> {
                                fallbackOffer = decision.offer
                                reconnectStatus = null
                                return
                            }
                            is PolicyDecision.Retry -> {
                                reconnectStatus = texts.alternativeDecoding(decision.step, decision.max)
                                if (decision.switchToSoftwareRender) {
                                    // PlayerScreen erzeugt den Player neu im Software-Modus und lädt an gleicher Stelle.
                                    softwareRenderRequested = true
                                    return
                                }
                                p.setProperty("hwdec", hwdecFor(p.mode, decision.hwdec))
                                p.load(request.url, request.userAgent, request.referrer, if (request.isLive) 0.0 else lastGoodPos)
                                dog.onLoadStarted(nowMs())
                                lastErrorSeq = p.state.value.errorSeq
                                reloaded = true
                                continue
                            }
                        }
                    }
                }
                val action = dog.onTick(
                    WatchdogInput(nowMs(), s.positionSec, s.paused, s.pausedForCache, s.loaded, s.eof, errored, request.isLive, s.hasVideo),
                )
                when (action) {
                    WatchdogAction.None -> if (reloaded && s.loaded && !s.buffering) {
                        reconnectStatus = null
                        reloaded = false
                    }
                    WatchdogAction.GiveUp -> {
                        reconnectStatus = null
                        return
                    }
                    is WatchdogAction.Reconnect -> {
                        reconnectStatus = texts.reconnecting(action.attempt, action.max)
                        delay(action.delayMs)
                        p.load(request.url, request.userAgent, request.referrer, if (request.isLive) 0.0 else lastGoodPos)
                        dog.onLoadStarted(nowMs())
                        lastErrorSeq = p.state.value.errorSeq
                        reloaded = true
                    }
                }
            }
        } finally {
            reconnectStatus = null
        }
    }

    /** Tastatursteuerung während der Wiedergabe; `true`, wenn verarbeitet. */
    /** Zeitpunkt der letzten echten Nutzereingabe (Maus bewegt, Taste) – steuert das Ausblenden der Leiste. */
    var lastActivityMs by mutableLongStateOf(System.currentTimeMillis())

    /** Info-Overlay (Taste I). */
    var statsVisible by mutableStateOf(false)

    /** Zusätzliche Tastenkürzel der Player-Menüs (setzt der PlayerScreen); `true`, wenn verarbeitet. */
    var extraKeyHandler: ((KeyEvent) -> Boolean)? = null

    fun handleKey(event: KeyEvent, windowState: WindowState, onBack: () -> Unit): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        lastActivityMs = System.currentTimeMillis()
        val p = player
        when (event.key) {
            Key.Escape -> if (windowState.placement == WindowPlacement.Fullscreen) {
                windowState.placement = WindowPlacement.Floating
            } else {
                onBack()
            }
            Key.F, Key.F11 -> windowState.toggleFullscreen()
            Key.Spacebar -> p?.togglePause()
            Key.DirectionLeft -> p?.seekRelative(-MpvUserDefaults.seekSeconds)
            Key.DirectionRight -> p?.seekRelative(MpvUserDefaults.seekSeconds)
            Key.DirectionUp -> p?.changeVolume(5)
            Key.DirectionDown -> p?.changeVolume(-5)
            Key.A -> p?.cycleAudio()
            Key.S -> p?.cycleSubtitles()
            Key.I -> statsVisible = !statsVisible
            else -> return extraKeyHandler?.invoke(event) ?: false
        }
        return true
    }
}

fun WindowState.toggleFullscreen() {
    placement = if (placement == WindowPlacement.Fullscreen) WindowPlacement.Floating else WindowPlacement.Fullscreen
}

/**
 * Vollflächiger Player. [onProgress] wird etwa alle 10 s und beim Schließen mit Position/Dauer (ms) aufgerufen.
 */
@Composable
fun PlayerScreen(
    request: PlaybackRequest,
    controller: PlaybackController,
    mode: RenderMode,
    windowState: WindowState,
    texts: Texts,
    onClose: () -> Unit,
    onProgress: (positionMs: Long, durationMs: Long) -> Unit,
    extraControls: @Composable RowScope.(MpvPlayer) -> Unit = {},
    onMiniPlayer: ((positionMs: Long) -> Unit)? = null,
    /** Trakt-Scrobbling (Start/Pause/Stop mit Fortschritt in Prozent); nur für Filme/Episoden aufgerufen. */
    onScrobble: (com.c0replayer.core.model.PlaybackAction, Double) -> Unit = { _, _ -> },
    /** Übergabe an externe Player, wenn die adaptive Kette aufgibt (nur bei aktivierter Einstellung). */
    externalPlayers: com.c0replayer.desktop.external.ExternalPlayerLauncher? = null,
    /** Sender-Liste, EPG und OpenSubtitles für die Player-Menüs (alles optional). */
    extras: PlayerExtras = PlayerExtras.None,
) {
    val player = controller.player
    val state by (player?.state ?: remember { MutableStateFlow(PlayerState()) }).collectAsState()
    val libError = controller.lib.exceptionOrNull()
    // Geänderte Audio-/Bild-/Untertitel-Einstellungen sofort in den laufenden Player übernehmen (ohne den bereits
    // beim Start angewandten Anfangswert).
    LaunchedEffect(player) {
        if (player != null) {
            MpvUserDefaults.liveOptions.drop(1).collect { live -> live.forEach { (name, value) -> player.setProperty(name, value) } }
        }
    }

    // Player erzeugen (bei nativer Ausgabe erst, wenn das eingebettete Fenster existiert) und laden.
    // Scheitert die GPU-Ausgabe (kein nutzbarer Treiber), automatisch und an gleicher Stelle auf die kompatible
    // Software-Ausgabe wechseln.
    var effectiveMode by remember(request, mode) { mutableStateOf(mode) }
    var resumeMs by remember(request) { mutableLongStateOf(request.startPositionMs) }
    LaunchedEffect(state.videoOutputFailed, effectiveMode) {
        if (state.videoOutputFailed && effectiveMode == RenderMode.Native) {
            resumeMs = (state.positionSec * 1000).toLong().takeIf { it > 0 } ?: request.startPositionMs
            effectiveMode = RenderMode.Software
        }
    }
    LaunchedEffect(request, effectiveMode) {
        if (libError != null) return@LaunchedEffect
        var created: MpvPlayer? = null
        for (attempt in 0 until START_ATTEMPTS) {
            created = controller.start(effectiveMode)
            if (created != null || controller.startError != null) break
            delay(50)
        }
        created?.let { controller.prepare(it, request) }
        created?.load(request.url, request.userAgent, request.referrer, resumeMs / 1000.0)
    }
    LaunchedEffect(controller.softwareRenderRequested, effectiveMode) {
        if (controller.softwareRenderRequested && effectiveMode == RenderMode.Native) {
            resumeMs = if (request.isLive) 0L else (controller.player?.state?.value?.positionSec?.times(1000))?.toLong()?.takeIf { it > 0 } ?: request.startPositionMs
            effectiveMode = RenderMode.Software
        }
    }
    LaunchedEffect(player, request) {
        val p = player ?: return@LaunchedEffect
        controller.watch(p, request, texts)
    }
    DisposableEffect(request) {
        onDispose {
            controller.player?.state?.value?.let { s ->
                if (s.durationSec > 0) onProgress((s.positionSec * 1000).toLong(), (s.durationSec * 1000).toLong())
                if (request.progress != null && s.loaded) {
                    onScrobble(com.c0replayer.core.model.PlaybackAction.STOP, scrobblePercent(s.positionSec, s.durationSec))
                }
            }
            controller.release()
            controller.endSession()
        }
    }
    LaunchedEffect(request, state.loaded, state.paused) {
        if (request.progress == null || !state.loaded) return@LaunchedEffect
        val action = if (state.paused) com.c0replayer.core.model.PlaybackAction.PAUSE else com.c0replayer.core.model.PlaybackAction.START
        onScrobble(action, scrobblePercent(state.positionSec, state.durationSec))
    }
    LaunchedEffect(player, request) {
        if (request.progress == null) return@LaunchedEffect
        while (true) {
            delay(PROGRESS_INTERVAL_MS)
            val s = player?.state?.value ?: continue
            if (s.durationSec > 0 && s.positionSec > 0) onProgress((s.positionSec * 1000).toLong(), (s.durationSec * 1000).toLong())
        }
    }

    val session = remember { PlayerSession() }
    val channelList by (extras.channels ?: remember { emptyFlow<List<com.c0replayer.core.model.Channel>>() }).collectAsState(emptyList())
    val zapHistory = remember { ZapHistory() }
    val externalScope = rememberCoroutineScope()
    var consent by remember { mutableStateOf<com.c0replayer.desktop.external.ExternalPlayerLauncher.OfferResult.Ready?>(null) }
    var externalError by remember { mutableStateOf<String?>(null) }
    val openExternal: () -> Unit = {
        val launcher = externalPlayers
        if (launcher != null) {
            externalScope.launch {
                val headers = buildMap {
                    com.c0replayer.core.model.UserAgents.first(request.userAgent)?.let { put("User-Agent", it) }
                    request.referrer?.let { put("Referer", it) }
                }
                when (val r = withContext(Dispatchers.IO) { launcher.offer(request.url, headers) }) {
                    is com.c0replayer.desktop.external.ExternalPlayerLauncher.OfferResult.Ready ->
                        if (r.needsConsent) consent = r
                        else withContext(Dispatchers.IO) { launcher.launch(r) }
                            .onFailure { externalError = texts.extStartFailed }
                    com.c0replayer.desktop.external.ExternalPlayerLauncher.OfferResult.NoPlayer -> externalError = texts.extNone
                    com.c0replayer.desktop.external.ExternalPlayerLauncher.OfferResult.InvalidUrl -> externalError = texts.extStartFailed
                }
            }
        }
    }
    val zap: (Int) -> Unit = { step ->
        val current = extras.channel
        if (current != null) {
            ChannelNav.neighbor(channelList, current.id, step)?.let { extras.onPlayChannel?.invoke(it) }
        }
    }
    val recall: () -> Unit = {
        val id = session.previousChannelId
        if (id != null) channelList.firstOrNull { it.id == id }?.let { extras.onPlayChannel?.invoke(it) }
    }
    val ui = PlayerUi(
        session = session,
        extras = extras,
        channels = channelList,
        onZap = zap,
        onRecall = recall,
        onOpenExternal = if (externalPlayers != null) openExternal else null,
        onToggleStats = { controller.statsVisible = !controller.statsVisible },
    )
    val currentZap by rememberUpdatedState(zap)
    val currentRecall by rememberUpdatedState(recall)
    // Neuer Inhalt: Tempo/Bildmodus zurücksetzen; neuer Player: Sitzungszustand übernehmen.
    LaunchedEffect(request.url) { session.resetForNewContent() }
    LaunchedEffect(player, request.url) {
        val p = player ?: return@LaunchedEffect
        session.apply(p, request.isLive)
        // getProperty blockiert auf den mpv-Thread: nur auf IO.
        session.audioDelayBaseMs = withContext(Dispatchers.IO) { AudioDelayLogic.fromMpvSeconds(p.getProperty("audio-delay")) }
    }
    LaunchedEffect(extras.channel?.id) {
        extras.channel?.let {
            zapHistory.onPlayed(it.id)
            session.previousChannelId = zapHistory.previousId
        }
    }
    // EPG Jetzt/Weiter (nur Live), minütlich aktualisiert.
    LaunchedEffect(extras.channel?.id, extras.nowNext) {
        val channel = extras.channel
        val provider = extras.nowNext
        session.nowProgram = null
        session.nextProgram = null
        if (channel == null || provider == null || !request.isLive) return@LaunchedEffect
        while (true) {
            runCatching { provider(channel) }.getOrNull()?.let { (now, next) ->
                session.nowProgram = now
                session.nextProgram = next
            }
            delay(EPG_REFRESH_MS)
        }
    }
    // Sleep-Timer: pausiert bei Ablauf bzw. am Ende der Folge.
    LaunchedEffect(player) {
        while (true) {
            delay(SLEEP_TICK_MS)
            val p = player ?: continue
            val sleep = session.sleep
            if (!sleep.active) continue
            val s = p.state.value
            val atEnd = sleep.atEndOfItem && s.durationSec > 0 && s.positionSec >= s.durationSec - SLEEP_END_SLACK_SEC
            if (sleep.isExpired(System.currentTimeMillis()) || atEnd) {
                p.setProperty("pause", "yes")
                session.sleep = sleep.cancel()
                session.toast = texts.pmSleep
            }
        }
    }
    LaunchedEffect(session.toast) {
        if (session.toast != null) {
            delay(TOAST_MS)
            session.toast = null
        }
    }
    DisposableEffect(controller, request) {
        controller.extraKeyHandler = handler@{ event ->
            val p = controller.player ?: return@handler false
            when (event.key) {
                Key.M -> session.menuOpen = !session.menuOpen
                Key.Z -> {
                    session.setZoom(p, session.zoom.next())
                    session.toast = zoomToast(session.zoom, texts)
                }
                Key.LeftBracket, Key.RightBracket -> {
                    if (request.isLive) return@handler false
                    session.setSpeed(p, SpeedLogic.step(session.speed, if (event.key == Key.RightBracket) 1 else -1))
                    session.toast = "${texts.pmSpeed}: ${SpeedLogic.label(session.speed)}"
                }
                Key.Comma, Key.Period -> {
                    val current = session.audioDelayOverrideMs ?: session.audioDelayBaseMs
                    val delta = if (event.key == Key.Period) AudioDelayLogic.STEP_MS else -AudioDelayLogic.STEP_MS
                    session.setAudioDelay(p, AudioDelayLogic.step(current, delta))
                    session.toast = "${texts.pmAudioDelay}: ${AudioDelayLogic.label(session.audioDelayOverrideMs ?: 0)}"
                }
                Key.T -> {
                    session.sleep = session.sleep.cycle(System.currentTimeMillis(), allowEndOfItem = !request.isLive)
                    session.toast = if (session.sleep.active) texts.pmSleep + ": " + (session.sleep.endsAtMs?.let { texts.pmSleepMinutes(SleepTimerState.MINUTES[session.sleep.step]) } ?: texts.pmSleepEndOfItem) else texts.pmSleep + ": " + texts.pmSleepOff
                }
                Key.PageUp -> currentZap(1)
                Key.PageDown -> currentZap(-1)
                Key.Backspace -> currentRecall()
                else -> return@handler false
            }
            true
        }
        onDispose { controller.extraKeyHandler = null }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (effectiveMode) {
                RenderMode.Software -> SoftwareVideo(controller, player, state, request, windowState, texts, onClose, extraControls, onMiniPlayer, ui)
                RenderMode.Native -> SwingPanel(factory = { controller.nativeCanvas }, modifier = Modifier.fillMaxSize())
            }
            if (controller.statsVisible && player != null) {
                PlayerStatsOverlay(player, effectiveMode, texts, Modifier.align(Alignment.TopStart))
            }
            session.toast?.let { text ->
                GlassSurface(
                    state = null,
                    modifier = Modifier.align(Alignment.TopEnd).padding(C0reTheme.spacing.l),
                    shape = MaterialTheme.shapes.medium,
                ) { Text(text, Modifier.padding(C0reTheme.spacing.m), style = MaterialTheme.typography.titleSmall) }
            }
            val offer = controller.fallbackOffer
            val message = libError?.let { texts.libMissing } ?: controller.startError ?: controller.reconnectStatus
                ?: state.error ?: offer?.diagnosis
            val canOfferExternal = offer?.offerExternal == true && externalPlayers?.offerOnPlaybackError == true
            if (message != null || externalError != null) {
                GlassSurface(
                    state = null,
                    modifier = Modifier.align(Alignment.TopCenter).padding(C0reTheme.spacing.l),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(Modifier.padding(C0reTheme.spacing.m), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                        Text(
                            externalError ?: message.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        if (canOfferExternal && externalPlayers != null) {
                            GlassButton(onClick = openExternal) { Text(texts.extOpenExternal) }
                        }
                    }
                }
            }
            consent?.let { ready ->
                com.c0replayer.desktop.external.ExternalPlayerConsentDialog(
                    texts = texts,
                    player = ready.player,
                    url = ready.url,
                    credentialsWarning = ready.credentialsWarning,
                    onConfirm = { dontAsk ->
                        consent = null
                        externalScope.launch {
                            withContext(Dispatchers.IO) { externalPlayers?.launch(ready, dontAsk) }
                                ?.onFailure { externalError = texts.extStartFailed }
                        }
                    },
                    onDismiss = { consent = null },
                )
            }
        }
        if (effectiveMode == RenderMode.Native && player != null) {
            // Das native Videofenster nimmt der App die Mausereignisse ab: Bewegungen über die systemweite
            // Zeigerposition erkennen, damit Leiste und Zeiger auch hier nach 5 s ohne Eingabe verschwinden.
            var nativeNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) {
                var last: java.awt.Point? = null
                while (true) {
                    delay(NATIVE_POINTER_POLL_MS)
                    val p = runCatching { java.awt.MouseInfo.getPointerInfo()?.location }.getOrNull()
                    if (p != null && last != null && p.distance(last) > POINTER_SLOP_PX) {
                        controller.lastActivityMs = System.currentTimeMillis()
                    }
                    last = p
                    nativeNow = System.currentTimeMillis()
                }
            }
            val nativeControlsVisible = state.paused || !state.loaded || session.menuOpen || nativeNow - controller.lastActivityMs < CONTROLS_TIMEOUT_MS
            LaunchedEffect(nativeControlsVisible) {
                controller.nativeCanvas.cursor = if (nativeControlsVisible) java.awt.Cursor.getDefaultCursor() else BlankAwtCursor
            }
            if (nativeControlsVisible) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Controls(player, state, request, windowState, texts, null, onClose, extraControls, onMiniPlayer, ui)
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SoftwareVideo(
    controller: PlaybackController,
    player: MpvPlayer?,
    state: PlayerState,
    request: PlaybackRequest,
    windowState: WindowState,
    texts: Texts,
    onClose: () -> Unit,
    extraControls: @Composable RowScope.(MpvPlayer) -> Unit,
    onMiniPlayer: ((positionMs: Long) -> Unit)?,
    ui: PlayerUi,
) {
    val renderer = player?.softwareRenderer
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var lastPointer by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(250)
            now = System.currentTimeMillis()
        }
    }
    // Nur echte Eingaben zählen: Compose meldet auch bei Layoutänderungen unter dem ruhenden Zeiger „Move“.
    val idle = now - controller.lastActivityMs >= CONTROLS_TIMEOUT_MS
    val controlsVisible = state.paused || !state.loaded || !idle || ui.session.menuOpen

    Box(
        Modifier.fillMaxSize()
            .onPointerEvent(PointerEventType.Move) { event ->
                val position = event.changes.firstOrNull()?.position ?: return@onPointerEvent
                val last = lastPointer
                lastPointer = position
                if (last == null || (position - last).getDistance() > POINTER_SLOP_PX) {
                    controller.lastActivityMs = System.currentTimeMillis()
                    now = controller.lastActivityMs
                }
            }
            .onPointerEvent(PointerEventType.Press) { controller.lastActivityMs = System.currentTimeMillis() }
            .then(if (controlsVisible) Modifier else Modifier.pointerHoverIcon(HiddenCursor)),
    ) {
        if (renderer != null) {
            Canvas(Modifier.fillMaxSize().onSizeChanged { renderer.setSurfaceSize(it.width, it.height) }) {
                renderer.frameNumber
                val image = renderer.image
                if (image != null) {
                    // Seitenverhältnis erhalten, Skalierung durch Skia (GPU).
                    val scale = minOf(size.width / image.width, size.height / image.height)
                    val w = (image.width * scale).toInt()
                    val h = (image.height * scale).toInt()
                    drawImage(
                        image,
                        dstOffset = IntOffset(((size.width - w) / 2).toInt(), ((size.height - h) / 2).toInt()),
                        dstSize = IntSize(w, h),
                        filterQuality = FilterQuality.Medium,
                    )
                    renderer.onFrameDrawn()
                }
            }
        }
        if (state.buffering && state.error == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
        AnimatedVisibility(
            visible = controlsVisible && player != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))) {
                if (player != null) Controls(player, state, request, windowState, texts, renderer, onClose, extraControls, onMiniPlayer, ui)
            }
        }
    }
}

@Composable
private fun Controls(
    player: MpvPlayer,
    state: PlayerState,
    request: PlaybackRequest,
    windowState: WindowState,
    texts: Texts,
    renderer: SoftwareRenderer?,
    onClose: () -> Unit,
    extraControls: @Composable RowScope.(MpvPlayer) -> Unit,
    onMiniPlayer: ((positionMs: Long) -> Unit)?,
    ui: PlayerUi,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var showTracks by remember { mutableStateOf(false) }
    val textColor = MaterialTheme.colorScheme.onSurface
    val seekable = !request.isLive && state.durationSec > 0
    GlassSurface(
        state = null,
        modifier = Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
        shape = MaterialTheme.shapes.large,
    ) {
    Column(Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m)) {
        Text(
            listOfNotNull(request.title, request.subtitle).joinToString("  ·  "),
            color = textColor,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (request.isLive) EpgNowNextLine(ui.session, texts)
        if (seekable) {
            GlassSlider(
                value = if (dragging) dragValue else state.positionSec.toFloat(),
                valueRange = 0f..state.durationSec.toFloat(),
                onValueChange = {
                    dragging = true
                    dragValue = it
                },
                onValueChangeFinished = {
                    player.seekAbsolute(dragValue.toDouble())
                    dragging = false
                },
                onVideo = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
            GlassIconButton(icon = C0reIcons.Back, contentDescription = texts.back, onClick = onClose)
            GlassIconButton(
                icon = if (state.paused) C0reIcons.Play else C0reIcons.Pause,
                contentDescription = null,
                onClick = player::togglePause,
            )
            if (!request.isLive) {
                GlassButton(onClick = { player.seekRelative(-MpvUserDefaults.seekSeconds) }, style = GlassButtonStyle.Ghost) { Text("−${MpvUserDefaults.seekSeconds} s") }
                GlassButton(onClick = { player.seekRelative(MpvUserDefaults.seekSeconds) }, style = GlassButtonStyle.Ghost) { Text("+${MpvUserDefaults.seekSeconds} s") }
            }
            Text(
                if (seekable) "${formatTime(state.positionSec)} / ${formatTime(state.durationSec)}" else texts.live,
                color = textColor,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = C0reTheme.spacing.s),
            )
            Spacer(Modifier.width(C0reTheme.spacing.s))
            GlassButton(onClick = { player.changeVolume(-5) }, style = GlassButtonStyle.Ghost) { Text("−") }
            Text("${state.volume} %", color = textColor, style = MaterialTheme.typography.labelLarge)
            GlassButton(onClick = { player.changeVolume(5) }, style = GlassButtonStyle.Ghost) { Text("+") }
            GlassButton(onClick = player::cycleAudio, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Audio) {
                Text("${texts.audio}: ${state.audioTrack ?: "–"}")
            }
            GlassButton(onClick = player::cycleSubtitles, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Subtitles) {
                Text("${texts.subtitles}: ${state.subtitleTrack ?: "–"}")
            }
            GlassButton(onClick = { showTracks = !showTracks }, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Subtitles) {
                Text(texts.avTracksButton)
            }
            if (ui.canZap && request.isLive) {
                HintTooltip(texts.pmPrevChannelTip) {
                    GlassButton(onClick = { ui.onZap(-1) }, style = GlassButtonStyle.Ghost) { Text("CH −") }
                }
                HintTooltip(texts.pmNextChannelTip) {
                    GlassButton(onClick = { ui.onZap(1) }, style = GlassButtonStyle.Ghost) { Text("CH +") }
                }
                if (ui.session.previousChannelId != null) {
                    HintTooltip(texts.pmLastChannelTip) {
                        GlassButton(onClick = ui.onRecall, style = GlassButtonStyle.Ghost) { Text(texts.pmLastChannel) }
                    }
                }
            }
            HintTooltip(texts.pmMenuTip) {
                GlassButton(onClick = { ui.session.menuOpen = !ui.session.menuOpen }, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Settings) {
                    Text(texts.pmMenu)
                }
            }
            Spacer(Modifier.weight(1f))
            extraControls(player)
            if (onMiniPlayer != null) {
                GlassButton(onClick = { onMiniPlayer((state.positionSec * 1000).toLong()) }, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Pip) {
                    Text(texts.miniPlayer)
                }
            }
            GlassButton(onClick = { windowState.toggleFullscreen() }, style = GlassButtonStyle.Ghost) {
                Text(if (windowState.placement == WindowPlacement.Fullscreen) texts.exitFullscreen else texts.fullscreen)
            }
        }
        if (showTracks) PlayerTrackMenu(player, texts) { showTracks = false }
        if (ui.session.menuOpen) {
            var menuNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(1_000)
                    menuNow = System.currentTimeMillis()
                }
            }
            PlayerOptionsMenu(player, ui, request.isLive, request.title, menuNow, texts) { ui.session.menuOpen = false }
        }
        val info = listOfNotNull(
            state.videoSize,
            state.fps?.let { "$it fps" },
            state.hwdec?.takeIf { it != "no" }?.let { "hwdec $it" },
            renderer?.let { "frames ${it.stats}" },
        ).joinToString("  ·  ")
        Text(
            if (info.isEmpty()) "${texts.shortcuts} · M ${texts.pmMenu}" else "$info  ·  ${texts.shortcuts} · M ${texts.pmMenu}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    }
}

private const val CONTROLS_TIMEOUT_MS = 5_000L
private const val EPG_REFRESH_MS = 60_000L
private const val SLEEP_TICK_MS = 1_000L
private const val SLEEP_END_SLACK_SEC = 1.0
private const val TOAST_MS = 2_000L

private fun zoomToast(mode: ZoomMode, texts: Texts): String = texts.pmZoom + ": " + when (mode) {
    ZoomMode.FIT -> texts.pmZoomFit
    ZoomMode.FILL -> texts.pmZoomFill
    ZoomMode.ZOOM -> texts.pmZoomCrop
    ZoomMode.RATIO_16_9 -> "16:9"
    ZoomMode.RATIO_4_3 -> "4:3"
}

/** „Jetzt / Weiter“ aus dem EPG im Live-Overlay. */
@Composable
private fun EpgNowNextLine(session: PlayerSession, texts: Texts) {
    val now = session.nowProgram
    val next = session.nextProgram
    if (now == null && next == null) return
    val format = remember { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT) }
    fun span(p: com.c0replayer.core.model.EpgProgram) = "${format.format(java.util.Date(p.startMs))}–${format.format(java.util.Date(p.endMs))}"
    val text = listOfNotNull(
        now?.let { "${texts.pmNowLabel}: ${it.title} (${span(it)})" },
        next?.let { "${texts.pmNextLabel}: ${it.title} (${span(it)})" },
    ).joinToString("  ·  ")
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
private const val NATIVE_POINTER_POLL_MS = 200L

/** Unsichtbarer AWT-Zeiger für das native Videofenster. */
private val BlankAwtCursor: java.awt.Cursor by lazy {
    java.awt.Toolkit.getDefaultToolkit().createCustomCursor(
        java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB),
        java.awt.Point(0, 0),
        "c0re-hidden",
    )
}
private const val POINTER_SLOP_PX = 3f

/** Unsichtbarer Mauszeiger, solange die Steuerleiste ausgeblendet ist. */
private val HiddenCursor: androidx.compose.ui.input.pointer.PointerIcon by lazy {
    val image = java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB)
    androidx.compose.ui.input.pointer.PointerIcon(
        java.awt.Toolkit.getDefaultToolkit().createCustomCursor(image, java.awt.Point(0, 0), "hidden"),
    )
}
private const val PROGRESS_INTERVAL_MS = 10_000L
private const val START_ATTEMPTS = 50
private const val WATCHDOG_TICK_MS = 1_000L
private const val CLASSIFY_LOG_LINES = 15

/** Fortschritt in Prozent (0..100) für das Scrobbling. */
internal fun scrobblePercent(positionSec: Double, durationSec: Double): Double =
    if (durationSec > 0) (positionSec / durationSec * 100.0).coerceIn(0.0, 100.0) else 0.0
