package com.c0replayer.feature.playerui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.c0replayer.feature.playerui.components.PlayerOverlay
import com.c0replayer.feature.playerui.components.ReconnectBanner
import com.c0replayer.feature.playerui.components.TrackSheet
import com.c0replayer.feature.playerui.components.VideoSurface
import com.c0replayer.feature.playerui.gesture.GestureHud
import com.c0replayer.feature.playerui.gesture.findActivity
import com.c0replayer.feature.playerui.gesture.ChannelZap
import com.c0replayer.feature.playerui.gesture.playerGestures
import com.c0replayer.feature.playerui.gesture.rememberDeviceLevels
import com.c0replayer.core.player.cast.CastError
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.c0replayer.core.model.AspectMode
import kotlinx.coroutines.delay

private enum class PlayerSheet { TRACKS, AUDIO_DELAY }

private const val OVERLAY_AUTO_HIDE_MS = 4_000L
private const val TOAST_HUD_MS = 1_200L

/**
 * Vollbild-Player mit Touch-Gesten, Overlay, Tonspur-/Untertitel-Menü, Audio-Delay, PiP und Cast.
 * Beim Verlassen wird die Wiedergabe gestoppt – außer im Bild-in-Bild-Modus.
 */
@Composable
fun PlayerScreenRoute(args: PlayerArgs, onBack: () -> Unit, onOpenMultiView: () -> Unit) {
    val viewModel: PlayerViewModel = hiltViewModel()
    LaunchedEffect(args) { viewModel.start(args) }
    LaunchedEffect(Unit) { viewModel.initializeCast() }
    PlayerScreen(viewModel = viewModel, onBack = onBack, onOpenMultiView = onOpenMultiView)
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
        }
        android.widget.Toast.makeText(castContext, message, android.widget.Toast.LENGTH_LONG).show()
        viewModel.clearCastError()
    }
    val inPip by viewModel.pipState.inPictureInPicture.collectAsStateWithLifecycle()

    val levels = rememberDeviceLevels()
    var overlayVisible by remember { mutableStateOf(true) }
    var interactions by remember { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    var gestureHud by remember { mutableStateOf<GestureHud?>(null) }
    var toast by remember { mutableStateOf<Pair<Int, AspectMode>?>(null) }
    var stylePreview by remember { mutableStateOf<SubtitleStyle?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Player-Instanz kann bei neuem Request (anderer User-Agent/Referrer) wechseln.
    val player = remember(playback.request, isCasting) { viewModel.player }

    SystemBarsAndScreenEffect(onRestore = { levels.resetBrightness() })

    DisposableEffect(viewModel) {
        viewModel.pipState.setPlayerVisible(true)
        onDispose {
            viewModel.pipState.setPlayerVisible(false)
            if (!viewModel.pipState.inPictureInPicture.value) viewModel.stopPlayback()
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

    BackHandler {
        when {
            sheet != null -> {
                sheet = null
                stylePreview = null
            }
            else -> onBack()
        }
    }

    val title = playback.request?.title.orEmpty()
    val actions = OverlayActions(
        onBack = onBack,
        onTogglePlay = {
            interactions++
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
        onZap = if (playback.isLive && screen.channel != null) {
            { step: Int ->
                interactions++
                viewModel.zap(step)
            }
        } else {
            null
        },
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
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        VideoSurface(
            player = player,
            aspectMode = settings.aspectMode,
            subtitleStyle = stylePreview ?: settings.subtitleStyle,
            modifier = Modifier.fillMaxSize(),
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
                        onTap = { overlayVisible = !overlayVisible },
                        onDoubleTap = {
                            viewModel.togglePlayPause()
                            interactions++
                        },
                        onSeek = { viewModel.seekTo(it) },
                        onHud = { gestureHud = it },
                        zapEnabled = playback.isLive && screen.channel != null,
                        zapLabel = { step -> viewModel.zapTarget(step)?.let(ChannelZap::label) },
                        onZap = { step ->
                            viewModel.zap(step)
                            interactions++
                        },
                    ),
            )

            AnimatedVisibility(visible = overlayVisible && errorMessage == null, enter = fadeIn(), exit = fadeOut()) {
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
                )
            }

            val showSpinner = (screen.isResolving || playback.isBuffering) && !overlayVisible && errorMessage == null
            if (showSpinner) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center).size(56.dp))
            }

            if (playback.isReconnecting) {
                ReconnectBanner(
                    attempt = playback.reconnectAttempt,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 56.dp),
                )
            }

            gestureHud?.let { GestureHudView(it, Modifier.align(Alignment.Center)) }
            if (gestureHud == null) {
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
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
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
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        val previousKeepOn = view.keepScreenOn
        view.keepScreenOn = true
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = previousKeepOn
            onRestore()
        }
    }
}
