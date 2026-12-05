package com.c0replayer.feature.playerui

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.c0replayer.core.designsystem.haptics.rememberC0reHaptics
import com.c0replayer.feature.playerui.input.PlayerKeyAction
import com.c0replayer.feature.playerui.input.PlayerKeyContext
import com.c0replayer.feature.playerui.input.PlayerKeyMap
import androidx.compose.ui.graphics.Color
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.theme.OnVideoColors
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.model.SubtitleStyle
import com.c0replayer.feature.playerui.components.AudioDelaySheet
import com.c0replayer.feature.playerui.components.ErrorCard
import com.c0replayer.feature.playerui.components.GestureHudView
import com.c0replayer.feature.playerui.components.HudPill
import com.c0replayer.feature.playerui.components.OverlayActions
import com.c0replayer.core.common.url.ExternalPlaybackUrls
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.feature.playerui.external.ExternalPlayerConsentDialog
import com.c0replayer.feature.playerui.external.openInExternalPlayer
import com.c0replayer.feature.playerui.components.PlaybackSheet
import com.c0replayer.feature.playerui.components.PlaybackSheetActions
import com.c0replayer.feature.playerui.components.PlayerOverlay
import com.c0replayer.feature.playerui.components.ReconnectBanner
import com.c0replayer.feature.playerui.components.DisplayModeMatcher
import com.c0replayer.feature.playerui.components.StatsPanel
import com.c0replayer.core.model.FrameRateMode
import com.c0replayer.feature.playerui.components.TrackSheet
import com.c0replayer.feature.playerui.components.VideoSurface
import com.c0replayer.feature.playerui.gesture.GestureHud
import com.c0replayer.feature.playerui.gesture.ZoomMath
import com.c0replayer.feature.playerui.gesture.ZoomState
import com.c0replayer.feature.playerui.gesture.findActivity
import com.c0replayer.feature.playerui.gesture.ChannelZap
import com.c0replayer.feature.playerui.gesture.playerGestures
import com.c0replayer.feature.playerui.gesture.rememberDeviceLevels
import com.c0replayer.core.player.cast.CastError
import com.c0replayer.feature.playerui.components.LocalCastController
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.c0replayer.core.model.AspectMode
import kotlinx.coroutines.delay

private enum class PlayerSheet { TRACKS, AUDIO_DELAY, PLAYBACK }

private const val OVERLAY_AUTO_HIDE_MS = 4_000L
private const val TOAST_HUD_MS = 1_200L

/**
 * Vollbild-Player mit Touch-Gesten, Overlay, Tonspur-/Untertitel-Menü, Audio-Delay, PiP und Cast.
 * Beim Verlassen läuft die Wiedergabe im Miniplayer ([MiniPlayerHost]) weiter.
 */
@Composable
fun PlayerScreenRoute(args: PlayerArgs, onBack: () -> Unit, onOpenMultiView: () -> Unit) {
    val viewModel: PlayerViewModel = hiltViewModel()
    LaunchedEffect(args) { viewModel.start(args) }
    LaunchedEffect(Unit) { viewModel.initializeCast() }
    PlayerScreen(
        viewModel = viewModel,
        onBack = onBack,
        // Multi-View nutzt eigene Player: Einzelwiedergabe vorher beenden (kein Miniplayer dahinter).
        onOpenMultiView = {
            viewModel.stopPlayback()
            onOpenMultiView()
        },
    )
}

@Composable
private fun PlayerScreen(viewModel: PlayerViewModel, onBack: () -> Unit, onOpenMultiView: () -> Unit) {
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apiKey by viewModel.openSubtitlesKey.collectAsStateWithLifecycle()
    val subtitleSearch by viewModel.subtitleSearch.collectAsStateWithLifecycle()
    val castAvailable by viewModel.castAvailable.collectAsStateWithLifecycle()
    val isCasting by viewModel.isCasting.collectAsStateWithLifecycle()
    val castError by viewModel.castError.collectAsStateWithLifecycle()
    val castContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(castError) {
        val error = castError ?: return@LaunchedEffect
        val message = when (error) {
            CastError.UNSUPPORTED_FORMAT -> R.string.playerui_cast_unsupported
            CastError.TRANSFER_FAILED -> R.string.playerui_cast_transfer_failed
            CastError.RELAY_UNAVAILABLE -> R.string.playerui_cast_relay_unavailable
        }
        android.widget.Toast.makeText(castContext, message, android.widget.Toast.LENGTH_LONG).show()
        viewModel.clearCastError()
    }
    val inPip by viewModel.pipState.inPictureInPicture.collectAsStateWithLifecycle()
    val expertMode by viewModel.expertMode.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val recordingNotice by viewModel.recordingNotice.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    LaunchedEffect(recordingNotice) {
        val endAt = recordingNotice ?: return@LaunchedEffect
        val time = android.text.format.DateFormat.getTimeFormat(castContext).format(java.util.Date(endAt))
        android.widget.Toast.makeText(castContext, resources.getString(R.string.playerui_recording_started, time), android.widget.Toast.LENGTH_LONG).show()
        viewModel.consumeRecordingNotice()
    }
    // Aufgelöste Stream-URL (kein c0re://-Platzhalter) für die Übergabe an externe Player; wird nie geloggt.
    val externalUrl = playback.request?.url?.takeIf {
        !playback.isCasting && ExternalPlaybackUrls.isLaunchable(it) && !SourceUrls.isPlaceholder(it)
    }
    var statsVisible by rememberSaveable { mutableStateOf(false) }
    // Erfassung nur, solange das Overlay sichtbar ist; beim Verlassen des Players wieder aus.
    DisposableEffect(statsVisible, expertMode) {
        viewModel.setStatsEnabled(statsVisible && expertMode)
        onDispose { viewModel.setStatsEnabled(false) }
    }
    DisplayModeMatcher(frameRate = playback.videoFrameRate, enabled = settings.frameRateMode == FrameRateMode.ALWAYS && !inPip)

    val levels = rememberDeviceLevels()
    var overlayVisible by remember { mutableStateOf(true) }
    var interactions by remember { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    var externalConsent by remember { mutableStateOf(false) }
    var gestureHud by remember { mutableStateOf<GestureHud?>(null) }
    var toast by remember { mutableStateOf<Pair<Int, AspectMode>?>(null) }
    var zoom by remember { mutableStateOf(ZoomState.Identity) }
    var zapToast by remember { mutableStateOf<GestureHud.Zap?>(null) }
    var stylePreview by remember { mutableStateOf<SubtitleStyle?>(null) }
    val localSubtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) viewModel.addLocalSubtitle(picked.toString(), displayNameOf(castContext, picked))
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val haptics = rememberC0reHaptics()

    // D-Pad/Fernbedienung: Fokusziele und Eingabemodus (zuletzt Taste statt Touch).
    val rootFocus = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    var keyboardMode by remember { mutableStateOf(false) }
    var overlayFocused by remember { mutableStateOf(false) }
    var errorFocused by remember { mutableStateOf(false) }
    var pendingControlsFocus by remember { mutableStateOf(false) }
    val consumedKeys = remember { mutableSetOf<Int>() }

    // Player-Instanz kann bei neuem Request (anderer User-Agent/Referrer) wechseln.
    val player = remember(playback.request, isCasting) { viewModel.player }

    SystemBarsAndScreenEffect(onRestore = { levels.resetBrightness() })

    DisposableEffect(viewModel) {
        viewModel.pipState.setPlayerVisible(true)
        onDispose {
            // Wiedergabe läuft weiter: der In-App-Miniplayer übernimmt (gestoppt wird nur über dessen Schließen).
            viewModel.pipState.setPlayerVisible(false)
        }
    }

    LaunchedEffect(playback.videoWidth, playback.videoHeight) {
        viewModel.pipState.setAspectRatio(playback.videoWidth, playback.videoHeight)
    }

    LaunchedEffect(overlayVisible, interactions, sheet, playback.isPlaying) {
        if (overlayVisible && sheet == null && playback.isPlaying) {
            delay(OVERLAY_AUTO_HIDE_MS)
            overlayVisible = false
        }
    }

    // Zoom gilt nur für den aktuellen Inhalt: bei Sender-/Inhaltswechsel zurücksetzen.
    LaunchedEffect(playback.request?.url) { zoom = ZoomState.Identity }

    LaunchedEffect(zapToast) {
        if (zapToast != null) {
            delay(TOAST_HUD_MS)
            zapToast = null
        }
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(TOAST_HUD_MS)
            toast = null
        }
    }

    LaunchedEffect(playback.isLive) {
        while (playback.isLive) {
            nowMs = System.currentTimeMillis()
            delay(30_000)
        }
    }

    // Zurück (auch Predictive Back): zuerst Sheet, dann (bei Fernbedienung) das Overlay, erst danach verlassen.
    BackHandler {
        when {
            sheet != null -> {
                sheet = null
                stylePreview = null
            }
            keyboardMode && overlayVisible && playback.errorMessage == null -> {
                overlayVisible = false
            }
            else -> onBack()
        }
    }

    // Startfokus beim Player selbst, damit Tasten ankommen; nach dem Ausblenden des Overlays dorthin zurück.
    LaunchedEffect(overlayVisible, inPip) {
        if (!overlayVisible || inPip) runCatching { rootFocus.requestFocus() }
    }

    val title = playback.request?.title.orEmpty()
    val canZap = playback.isLive && screen.channel != null
    val canRecall = canZap && screen.previousChannelId != null

    fun zapWithPreview(step: Int) {
        viewModel.zapTarget(step)?.let { target ->
            zapToast = GestureHud.Zap(step, ChannelZap.label(target), viewModel.zapNowTitle(step))
        }
        viewModel.zap(step)
    }
    val actions = OverlayActions(
        onBack = onBack,
        onTogglePlay = {
            interactions++
            haptics.confirm()
            viewModel.togglePlayPause()
        },
        onSeekBy = {
            interactions++
            viewModel.seekBy(it)
        },
        onSeekTo = {
            interactions++
            viewModel.seekTo(it)
        },
        onZap = if (canZap) {
            { step: Int ->
                interactions++
                haptics.tick()
                zapWithPreview(step)
            }
        } else {
            null
        },
        onRecallLastChannel = if (canRecall) {
            {
                interactions++
                haptics.tick()
                viewModel.recallLastChannel()
            }
        } else {
            null
        },
        onOpenPlaybackMenu = { sheet = PlayerSheet.PLAYBACK },
        onOpenTracks = { sheet = PlayerSheet.TRACKS },
        onOpenAudioDelay = { sheet = PlayerSheet.AUDIO_DELAY },
        onCycleAspect = {
            interactions++
            val next = PlayerText.nextAspect(settings.aspectMode)
            viewModel.cycleAspectMode()
            toast = interactions to next
        },
        onEnterPip = { viewModel.pipState.requestEnter() },
        onOpenMultiView = onOpenMultiView,
        onInteraction = { interactions++ },
        onToggleRecording = if (canZap && !isCasting) {
            {
                interactions++
                haptics.confirm()
                viewModel.toggleRecording()
            }
        } else {
            null
        },
        onToggleStats = if (expertMode) {
            {
                interactions++
                statsVisible = !statsVisible
            }
        } else {
            null
        },
    )

    val errorShown = !inPip && (screen.resolveError != null || playback.errorMessage != null)

    fun handleKey(action: PlayerKeyAction) {
        overlayVisible = true
        when (action) {
            PlayerKeyAction.TogglePlayPause -> actions.onTogglePlay()
            PlayerKeyAction.Play -> if (!playback.isPlaying) actions.onTogglePlay()
            PlayerKeyAction.Pause -> if (playback.isPlaying) actions.onTogglePlay()
            PlayerKeyAction.ShowOverlay -> Unit
            PlayerKeyAction.FocusControls -> pendingControlsFocus = true
            is PlayerKeyAction.SeekBy -> {
                haptics.tick()
                actions.onSeekBy(action.deltaMs)
            }
            is PlayerKeyAction.Zap -> actions.onZap?.invoke(action.step)
            PlayerKeyAction.RecallLastChannel -> actions.onRecallLastChannel?.invoke()
        }
    }

    // Start: Fokus beim Player, Startfokus Play/Pause (greift nur ohne Touch-Modus, z. B. TV/Fernbedienung).
    LaunchedEffect(Unit) {
        runCatching { rootFocus.requestFocus() }
        pendingControlsFocus = true
    }
    LaunchedEffect(errorShown) {
        if (errorShown) pendingControlsFocus = true
    }

    // Fokus auf Play/Pause bzw. „Erneut versuchen“ erst setzen, wenn das Overlay komponiert ist.
    LaunchedEffect(pendingControlsFocus, overlayVisible, errorShown) {
        if (!pendingControlsFocus) return@LaunchedEffect
        runCatching { if (errorShown) retryFocus.requestFocus() else playPauseFocus.requestFocus() }
        pendingControlsFocus = false
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(C0reBrand.Abyss)
            .onPreviewKeyEvent { event ->
                val keyCode = event.nativeKeyEvent.keyCode
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        interactions++
                        // Sheets liegen in eigenen Fenstern; Fehler- oder PiP-Zustand: nur Fokusnavigation.
                        if (sheet != null || inPip) return@onPreviewKeyEvent false
                        val context = PlayerKeyContext(
                            canSeek = !playback.isLive && playback.durationMs > 0 && !errorShown,
                            canZap = canZap,
                            controlsFocused = (overlayVisible && overlayFocused) || (errorShown && errorFocused),
                            seekIncrementMs = settings.seekIncrementMs.toLong(),
                        )
                        val action = PlayerKeyMap.map(keyCode, context)
                        if (action == null) {
                            // Unbehandelte Taste (z. B. Lautstärke): Overlay trotzdem einblenden, Taste nicht verbrauchen.
                            if (!overlayVisible && keyCode != android.view.KeyEvent.KEYCODE_BACK) overlayVisible = true
                            false
                        } else {
                            // Nur echte Steuertasten schalten in den Fernbedienungs-Modus (nicht Zurück/Lautstärke).
                            keyboardMode = true
                            consumedKeys += keyCode
                            if (event.nativeKeyEvent.repeatCount == 0 || action is PlayerKeyAction.SeekBy) handleKey(action)
                            true
                        }
                    }
                    KeyEventType.KeyUp -> consumedKeys.remove(keyCode)
                    else -> false
                }
            }
            .focusRequester(rootFocus)
            .focusable(),
    ) {
        VideoSurface(
            player = player,
            aspectMode = settings.aspectMode,
            subtitleStyle = stylePreview ?: settings.subtitleStyle,
            modifier = Modifier.fillMaxSize(),
            zoom = { zoom },
        )

        if (!inPip) {
            val errorMessage = screen.resolveError?.resolve(LocalResources.current) ?: playback.errorMessage
            Box(
                Modifier
                    .fillMaxSize()
                    .playerGestures(
                        enabled = errorMessage == null,
                        seekEnabled = !playback.isLive && playback.durationMs > 0,
                        levels = levels,
                        positionMs = { playback.positionMs },
                        durationMs = { playback.durationMs },
                        onTap = {
                            keyboardMode = false
                            overlayVisible = !overlayVisible
                        },
                        onDoubleTap = {
                            keyboardMode = false
                            haptics.confirm()
                            viewModel.togglePlayPause()
                            interactions++
                        },
                        onSeek = { viewModel.seekTo(it) },
                        onHud = { gestureHud = it },
                        zapEnabled = canZap,
                        zapLabel = { step -> viewModel.zapTarget(step)?.let(ChannelZap::label) },
                        onZap = { step ->
                            haptics.tick()
                            viewModel.zap(step)
                            interactions++
                        },
                        zapNow = viewModel::zapNowTitle,
                        zoomEnabled = true,
                        onZoom = { zoomChange, pan, size ->
                            val next = ZoomMath.apply(zoom, zoomChange, pan.x, pan.y, size.width.toFloat(), size.height.toFloat())
                            zoom = next
                            gestureHud = GestureHud.Zoom(next.scale)
                        },
                        onZoomEnd = { gestureHud = null },
                    ),
            )

            AnimatedVisibility(visible = overlayVisible && errorMessage == null, enter = fadeIn(), exit = fadeOut()) {
                CompositionLocalProvider(LocalCastController provides viewModel.castController) {
                    PlayerOverlay(
                        playback = playback,
                        title = title,
                        subtitle = playback.request?.subtitle,
                        nowProgram = screen.nowProgram,
                        nextProgram = screen.nextProgram,
                        nowMs = nowMs,
                        seekIncrementMs = settings.seekIncrementMs.toLong(),
                        aspectLabel = stringResource(PlayerText.aspectLabelRes(settings.aspectMode)),
                        castAvailable = castAvailable,
                        isCasting = isCasting,
                        actions = actions,
                        playPauseFocusRequester = playPauseFocus,
                        modifier = Modifier.onFocusChanged { overlayFocused = it.hasFocus },
                        isRecording = isRecording,
                    )
                }
            }

            val showSpinner = (screen.isResolving || playback.isBuffering) && !overlayVisible && errorMessage == null
            if (showSpinner) {
                CircularProgressIndicator(color = OnVideoColors.Content, modifier = Modifier.align(Alignment.Center).size(56.dp))
            }

            val currentStats = stats
            if (statsVisible && expertMode && currentStats != null) {
                StatsPanel(
                    stats = currentStats,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(start = 16.dp, top = 72.dp),
                )
            }

            val failover = playback.failover?.takeIf { it.inProgress }
            if (playback.isReconnecting || failover != null) {
                ReconnectBanner(
                    text = if (failover != null) {
                        stringResource(R.string.playerui_failover, failover.index, failover.total)
                    } else {
                        stringResource(R.string.playerui_reconnecting, playback.reconnectAttempt)
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 56.dp),
                )
            }

            gestureHud?.let { GestureHudView(it, Modifier.align(Alignment.Center)) }
            if (gestureHud == null) {
                zapToast?.let { GestureHudView(it, Modifier.align(Alignment.Center)) }
                toast?.let { (_, mode) -> HudPill(Icons.Filled.AspectRatio, stringResource(PlayerText.aspectLabelRes(mode)), Modifier.align(Alignment.Center)) }
                if (isCasting && toast == null) {
                    HudPill(Icons.Filled.Cast, stringResource(R.string.playerui_casting), Modifier.align(Alignment.Center).padding(top = 160.dp))
                }
            }

            if (errorMessage != null) {
                ErrorCard(
                    message = errorMessage,
                    onRetry = viewModel::retry,
                    onBack = onBack,
                    retryFocusRequester = retryFocus,
                    onOpenExternal = if (externalUrl != null && settings.offerExternalPlayerOnError) {
                        { externalConsent = true }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .onFocusChanged { errorFocused = it.hasFocus },
                )
            }
        }
    }

    val pendingExternalUrl = externalUrl
    if (!inPip && externalConsent && pendingExternalUrl != null) {
        ExternalPlayerConsentDialog(
            url = pendingExternalUrl,
            onConfirm = {
                externalConsent = false
                if (!openInExternalPlayer(castContext, pendingExternalUrl, playback.request?.mimeType)) {
                    android.widget.Toast.makeText(castContext, R.string.playerui_external_failed, android.widget.Toast.LENGTH_LONG).show()
                }
            },
            onDismiss = { externalConsent = false },
        )
    }

    if (!inPip) {
        when (sheet) {
            PlayerSheet.TRACKS -> TrackSheet(
                playback = playback,
                hasApiKey = !apiKey.isNullOrBlank(),
                initialQuery = title,
                initialLanguage = PlayerText.subtitleSearchLanguage(settings.preferredSubtitleLanguage, LocalConfiguration.current.locales[0].language),
                search = subtitleSearch,
                subtitleStyle = settings.subtitleStyle,
                onSelectTrack = viewModel::selectTrack,
                onDisableSubtitles = viewModel::disableSubtitles,
                onSearch = viewModel::searchSubtitles,
                onDownload = viewModel::downloadSubtitle,
                onPickLocalSubtitle = { localSubtitlePicker.launch(arrayOf("*/*")) },
                onSubtitleDelay = viewModel::setSubtitleDelay,
                onStylePreview = { stylePreview = it },
                onSaveStyle = {
                    viewModel.saveSubtitleStyle(it)
                    stylePreview = null
                },
                onDismiss = {
                    sheet = null
                    stylePreview = null
                },
            )
            PlayerSheet.AUDIO_DELAY -> AudioDelaySheet(
                delayMs = playback.audioDelayMs,
                onDelayChange = viewModel::setAudioDelay,
                nightMode = playback.nightMode,
                onNightModeChange = viewModel::setNightMode,
                onDismiss = { sheet = null },
            )
            PlayerSheet.PLAYBACK -> PlaybackSheet(
                playback = playback,
                zoomed = zoom.isZoomed,
                statsVisible = statsVisible,
                actions = PlaybackSheetActions(
                    onSelectQuality = viewModel::selectVideoQuality,
                    onSelectSpeed = viewModel::setPlaybackSpeed,
                    onStartSleepTimer = viewModel::startSleepTimer,
                    onSleepAtEndOfItem = viewModel::sleepAtEndOfItem,
                    onCancelSleepTimer = viewModel::cancelSleepTimer,
                    onResetZoom = { zoom = ZoomState.Identity },
                    onToggleStats = if (expertMode) {
                        { statsVisible = !statsVisible }
                    } else {
                        null
                    },
                    onOpenExternal = if (externalUrl != null) {
                        {
                            sheet = null
                            externalConsent = true
                        }
                    } else {
                        null
                    },
                ),
                onDismiss = { sheet = null },
            )
            null -> Unit
        }
    }
}

/** Blendet die Systemleisten aus, hält den Bildschirm an und stellt beides beim Verlassen wieder her. */
@Composable
private fun SystemBarsAndScreenEffect(onRestore: () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        // Vollbild bis in die Display-Aussparung (Notch) an den kurzen Kanten; Steuerelemente bleiben über
        // WindowInsets.safeDrawing außerhalb der Aussparung.
        val previousCutoutMode = window?.attributes?.layoutInDisplayCutoutMode
        window?.let {
            it.attributes = it.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        val previousKeepOn = view.keepScreenOn
        view.keepScreenOn = true
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (window != null && previousCutoutMode != null) {
                window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = previousCutoutMode }
            }
            view.keepScreenOn = previousKeepOn
            onRestore()
        }
    }
}

/** Anzeigename (Dateiname) eines per Dokumentenauswahl gewählten Inhalts; `null`, wenn nicht ermittelbar. */
private fun displayNameOf(context: android.content.Context, uri: android.net.Uri): String? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment
