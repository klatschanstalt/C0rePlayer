package com.c0replayer.feature.playerui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassSlider
import com.c0replayer.core.designsystem.component.pressScale
import com.c0replayer.core.designsystem.glass.glassHighlight
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.theme.OnVideoColors
import com.c0replayer.core.designsystem.theme.tabularNumbers
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.designsystem.component.LiveBadge
import com.c0replayer.core.designsystem.component.ProgressStrip
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassCard
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.player.engine.PlayerUiState
import com.c0replayer.feature.playerui.PlayerText
import com.c0replayer.feature.playerui.R
import com.c0replayer.feature.playerui.gesture.GestureHud

/** Callbacks der Overlay-Buttons. */
data class OverlayActions(
    val onBack: () -> Unit,
    val onTogglePlay: () -> Unit,
    val onSeekBy: (Long) -> Unit,
    val onSeekTo: (Long) -> Unit,
    val onOpenTracks: () -> Unit,
    val onOpenAudioDelay: () -> Unit,
    val onCycleAspect: () -> Unit,
    val onEnterPip: () -> Unit,
    val onOpenMultiView: () -> Unit,
    val onInteraction: () -> Unit,
    /** Senderwechsel (±1) bei Live-Streams; `null`, wenn nicht verfügbar. */
    val onZap: ((Int) -> Unit)? = null,
    /** Statistik-Overlay ein/aus; `null` blendet den Button aus (nur im Expertenmodus vorhanden). */
    val onToggleStats: (() -> Unit)? = null,
    /** Aufnahme starten/stoppen (nur Live-Sender); `null` blendet den Button aus. */
    val onToggleRecording: (() -> Unit)? = null,
    /** Wiedergabe-Menü (Qualität, Geschwindigkeit, Sleep-Timer, Zoom); `null` blendet den Button aus. */
    val onOpenPlaybackMenu: (() -> Unit)? = null,
    /** Zurück zum zuvor gespielten Sender (nur Live mit Vorgänger); `null` blendet den Button aus. */
    val onRecallLastChannel: (() -> Unit)? = null,
)

private val OnVideo = OnVideoColors.Content
private val OnVideoMuted = OnVideoColors.ContentSecondary

/** Aufnahme läuft: Azure-Blau (Designsystem kennt kein Rot) mit pulsierendem Glow. */
private val RecordingContainer = C0reBrand.Azure.copy(alpha = 0.55f)

private val BarShape: Shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)

/** Halbtransparente Leiste mit Lichtkante: Glas über Video ohne Blur (SurfaceView ist nicht blurbar). */
private fun Modifier.videoGlassBar(shape: Shape = BarShape): Modifier =
    this.clip(shape).background(OnVideoColors.ScrimLight, shape).background(OnVideoColors.Control, shape).glassHighlight(shape = shape)

/**
 * Zustandsloses Player-Overlay. Bewusst ohne Blur: Haze kann den Inhalt einer SurfaceView (Video) nicht unscharf
 * zeichnen; Lesbarkeit entsteht über halbtransparente Glas-Leisten (Scrim + Lichtkante) oben und unten.
 *
 * @param playPauseFocusRequester Startfokus für D-Pad/Fernbedienung.
 * @param animated `false` für deterministische Screenshots (keine Puls-/Einblend-Animation).
 */
@Composable
fun PlayerOverlay(
    playback: PlayerUiState,
    title: String,
    subtitle: String?,
    nowProgram: EpgProgram?,
    nextProgram: EpgProgram?,
    nowMs: Long,
    seekIncrementMs: Long,
    aspectLabel: String,
    castAvailable: Boolean,
    isCasting: Boolean,
    actions: OverlayActions,
    modifier: Modifier = Modifier,
    playPauseFocusRequester: FocusRequester = remember { FocusRequester() },
    animated: Boolean = true,
    isRecording: Boolean = false,
    channelLogo: (@Composable () -> Unit)? = null,
) {
    // Ein-/Ausblenden: Fade + Slide der Leisten beim Erscheinen (Ausblenden übernimmt der Eltern-AnimatedVisibility).
    var appeared by remember { mutableStateOf(!animated) }
    LaunchedEffect(Unit) { appeared = true }
    val enter by animateFloatAsState(if (appeared) 1f else 0f, tween(220), label = "playerBarsEnter")
    val slidePx = with(androidx.compose.ui.platform.LocalDensity.current) { 28.dp.toPx() }

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim-Verläufe: Leisten bleiben auch auf schwarzem oder hellem Video sichtbar.
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .align(Alignment.TopCenter)
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(OnVideoColors.TopGradient)),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(230.dp)
                .align(Alignment.BottomCenter)
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(OnVideoColors.BottomGradient)),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .graphicsLayer {
                    alpha = enter
                    translationY = -(1f - enter) * slidePx
                }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = C0reTheme.spacing.s, vertical = C0reTheme.spacing.s),
        ) {
            TopBar(
                isLive = playback.isLive,
                title = title,
                subtitle = subtitle,
                aspectLabel = aspectLabel,
                castAvailable = castAvailable,
                isCasting = isCasting,
                actions = actions,
                animated = animated,
                channelLogo = channelLogo,
            )
        }

        if (playback.errorMessage == null) {
            CenterControls(
                isPlaying = playback.isPlaying,
                isBuffering = playback.isBuffering,
                showSeek = !playback.isLive,
                seekIncrementMs = seekIncrementMs,
                actions = actions,
                playPauseFocusRequester = playPauseFocusRequester,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .graphicsLayer {
                    alpha = enter
                    translationY = (1f - enter) * slidePx
                }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(horizontal = C0reTheme.spacing.s, vertical = C0reTheme.spacing.s)
                .videoGlassBar()
                .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s),
            verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
        ) {
            if (playback.isLive) {
                LiveInfo(nowProgram, nextProgram, nowMs)
            } else {
                SeekBar(playback, seekIncrementMs, actions)
            }
            Spacer(Modifier.height(C0reTheme.spacing.xs))
            ActionRow(actions, isRecording, animated)
        }
    }
}

@Composable
private fun TopBar(
    isLive: Boolean,
    title: String,
    subtitle: String?,
    aspectLabel: String,
    castAvailable: Boolean,
    isCasting: Boolean,
    actions: OverlayActions,
    animated: Boolean,
    channelLogo: (@Composable () -> Unit)?,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .videoGlassBar()
            .padding(horizontal = C0reTheme.spacing.s, vertical = C0reTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
    ) {
        OverlayIconButton(
            icon = C0reIcons.Back,
            description = stringResource(R.string.playerui_back),
            onClick = actions.onBack,
            size = 40.dp,
            iconSize = 22.dp,
        )
        if (channelLogo != null) Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { channelLogo() }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = OnVideo,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank() || isLive) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                    if (isLive) LiveBadge(text = stringResource(R.string.playerui_live_badge), pulsing = animated)
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            subtitle,
                            color = OnVideoMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (castAvailable) {
                CastButton(
                    isCasting = isCasting,
                    tint = OnVideo,
                    modifier = Modifier
                        .c0reFocusIndication(shape = CircleShape)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(OnVideoColors.Control, CircleShape)
                        .glassHighlight(shape = CircleShape),
                )
            }
            ActionIcon(C0reIcons.Pip, stringResource(R.string.playerui_pip), actions.onEnterPip, compact = true)
            ActionIcon(C0reIcons.Subtitles, stringResource(R.string.playerui_tracks), actions.onOpenTracks, compact = true)
            actions.onOpenPlaybackMenu?.let { ActionIcon(Icons.Filled.Tune, stringResource(R.string.playerui_playback_menu), it, compact = true) }
            actions.onToggleStats?.let { ActionIcon(C0reIcons.Info, stringResource(R.string.playerui_stats_title), it, compact = true) }
        }
    }
}

@Composable
private fun CenterControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    showSeek: Boolean,
    seekIncrementMs: Long,
    actions: OverlayActions,
    playPauseFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val seconds = (seekIncrementMs / 1000).toInt()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xxl),
    ) {
        val zap = actions.onZap
        if (!showSeek && zap != null) {
            OverlayIconButton(Icons.Filled.SkipPrevious, stringResource(R.string.playerui_previous_channel), onClick = { zap(-1) })
        }
        if (showSeek) {
            OverlayIconButton(
                if (seconds == 10) Icons.Filled.Replay10 else Icons.Filled.FastRewind,
                pluralStringResource(R.plurals.playerui_seek_back, seconds, seconds),
                onClick = { actions.onSeekBy(-seekIncrementMs) },
            )
        }
        Box(contentAlignment = Alignment.Center) {
            // Morph: Icon-Crossfade Play <-> Pause im großen Glas-Kreis (pressScale/Lichtkante im Button).
            OverlayIconButton(
                icon = if (isPlaying) C0reIcons.Pause else C0reIcons.Play,
                description = stringResource(if (isPlaying) R.string.playerui_pause else R.string.playerui_play),
                onClick = actions.onTogglePlay,
                size = 80.dp,
                iconSize = 48.dp,
                emphasized = true,
                focusRequester = playPauseFocusRequester,
                morph = true,
            )
            if (isBuffering) CircularProgressIndicator(color = OnVideo, modifier = Modifier.size(88.dp), strokeWidth = 3.dp)
        }
        if (showSeek) {
            OverlayIconButton(
                if (seconds == 10) Icons.Filled.Forward10 else Icons.Filled.FastForward,
                pluralStringResource(R.plurals.playerui_seek_forward, seconds, seconds),
                onClick = { actions.onSeekBy(seekIncrementMs) },
            )
        }
        if (!showSeek && zap != null) {
            OverlayIconButton(Icons.Filled.SkipNext, stringResource(R.string.playerui_next_channel), onClick = { zap(1) })
        }
    }
}

/**
 * Runder Glas-Button über Video (Scrim-Fläche + Lichtkante statt Blur) mit pressScale und D-Pad-Fokus.
 * [glowPulse] lässt einen Azure-Glow pulsieren (Aufnahme aktiv); [morph] blendet Icon-Wechsel über.
 */
@Composable
private fun OverlayIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Dp = 60.dp,
    iconSize: Dp = 34.dp,
    emphasized: Boolean = false,
    focusRequester: FocusRequester? = null,
    glowPulse: State<Float>? = null,
    tinted: Boolean = false,
    morph: Boolean = false,
) {
    val requester = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressGlow by animateFloatAsState(if (pressed) 1f else 0f, label = "overlayBtnGlow")
    val fill = when {
        tinted -> RecordingContainer
        emphasized -> OnVideoColors.ControlPressed
        else -> OnVideoColors.Control
    }
    Box(
        modifier = Modifier
            .then(requester)
            .pressScale(interaction)
            .c0reFocusIndication(shape = CircleShape)
            .size(size)
            .clip(CircleShape)
            .background(fill, CircleShape)
            .glassHighlight(shape = CircleShape, glowAlpha = { maxOf(pressGlow, glowPulse?.value ?: 0f) })
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (morph) {
            Crossfade(targetState = icon, label = "overlayIconMorph") { shown ->
                Icon(shown, contentDescription = null, tint = OnVideo, modifier = Modifier.size(iconSize))
            }
        } else {
            Icon(icon, contentDescription = null, tint = OnVideo, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
private fun SeekBar(playback: PlayerUiState, seekIncrementMs: Long, actions: OverlayActions) {
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    val duration = playback.durationMs.coerceAtLeast(0)
    val position = dragPosition?.toLong() ?: playback.positionMs
    val positionText = TimeFormat.formatDuration(position)
    val durationText = if (duration > 0) TimeFormat.formatDuration(duration) else "--:--"
    val seekDescription = stringResource(R.string.playerui_seek_position, positionText, durationText)
    val timeStyle = MaterialTheme.typography.labelLarge.tabularNumbers()
    Column {
        GlassSlider(
            onVideo = true,
            value = if (duration > 0) position.coerceIn(0, duration).toFloat() else 0f,
            onValueChange = {
                dragPosition = it
                actions.onInteraction()
            },
            onValueChangeFinished = {
                dragPosition?.let { actions.onSeekTo(it.toLong()) }
                dragPosition = null
            },
            valueRange = 0f..(if (duration > 0) duration.toFloat() else 1f),
            enabled = duration > 0,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = seekDescription }
                // D-Pad: Links/Rechts spulen um den eingestellten Schritt (unabhängig von der Slider-Schrittweite).
                .onPreviewKeyEvent { event ->
                    val delta = when (event.nativeKeyEvent.keyCode) {
                        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> -seekIncrementMs
                        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> seekIncrementMs
                        else -> return@onPreviewKeyEvent false
                    }
                    if (duration <= 0) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) actions.onSeekBy(delta)
                    true
                },
        )
        Row(Modifier.fillMaxWidth()) {
            Text(positionText, color = OnVideo, style = timeStyle)
            Spacer(Modifier.weight(1f))
            Text(durationText, color = OnVideo, style = timeStyle)
        }
    }
}

@Composable
private fun LiveInfo(now: EpgProgram?, next: EpgProgram?, nowMs: Long) {
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { LocalizedTimeFormat.time(locale) }
    fun time(ms: Long) = LocalizedTimeFormat.format(timeFormat, ms)
    fun span(p: EpgProgram) = "${time(p.startMs)} – ${time(p.endMs)}"
    Column(
        Modifier.padding(bottom = C0reTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
    ) {
        if (now == null && next == null) {
            Text(stringResource(R.string.playerui_no_epg), color = OnVideoMuted, style = MaterialTheme.typography.bodyMedium)
        }
        now?.let { program ->
            Text(
                stringResource(R.string.playerui_epg_now, program.title),
                color = OnVideo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                ProgressStrip(
                    progress = TimeFormat.progress(program.startMs, program.endMs, nowMs),
                    modifier = Modifier.weight(1f),
                    trackColor = OnVideoColors.ProgressTrack,
                )
                Text(span(program), color = OnVideoMuted, style = MaterialTheme.typography.labelMedium.tabularNumbers())
            }
        }
        next?.let { program ->
            Text(
                stringResource(R.string.playerui_epg_next, time(program.startMs), program.title),
                color = OnVideoMuted,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActionRow(actions: OverlayActions, isRecording: Boolean, animated: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.onToggleRecording?.let { toggle ->
            val glow: State<Float>? = if (isRecording && animated && !C0reTheme.motion.reducedMotion) {
                rememberInfiniteTransition(label = "recordingGlow").animateFloat(
                    initialValue = 0.2f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
                    label = "recordingGlowAlpha",
                )
            } else {
                null
            }
            OverlayIconButton(
                icon = if (isRecording) Icons.Filled.Stop else C0reIcons.Record,
                description = stringResource(if (isRecording) R.string.playerui_record_stop else R.string.playerui_record_start),
                onClick = toggle,
                size = 48.dp,
                iconSize = 24.dp,
                tinted = isRecording,
                glowPulse = glow,
            )
        }
        actions.onRecallLastChannel?.let { ActionIcon(Icons.Filled.SwapHoriz, stringResource(R.string.playerui_last_channel), it) }
        ActionIcon(Icons.Filled.GraphicEq, stringResource(R.string.playerui_audio_delay), actions.onOpenAudioDelay)
        ActionIcon(Icons.Filled.GridView, stringResource(R.string.playerui_multiview), actions.onOpenMultiView)
    }
}

@Composable
private fun ActionIcon(icon: ImageVector, description: String, onClick: () -> Unit, compact: Boolean = false) {
    OverlayIconButton(
        icon = icon,
        description = description,
        onClick = onClick,
        size = if (compact) 40.dp else 48.dp,
        iconSize = if (compact) 22.dp else 24.dp,
    )
}

/** Zentrale Anzeige während einer Geste (Helligkeit, Lautstärke, Spulziel) oder eines kurzen Hinweises. */
@Composable
fun GestureHudView(hud: GestureHud, modifier: Modifier = Modifier) {
    if (hud is GestureHud.Zap) {
        ZapPreviewCard(hud, modifier)
        return
    }
    val (icon, text) = when (hud) {
        is GestureHud.Brightness -> Icons.Filled.BrightnessMedium to stringResource(R.string.playerui_percent, hud.percent)
        is GestureHud.Volume -> Icons.AutoMirrored.Filled.VolumeUp to stringResource(R.string.playerui_percent, hud.percent)
        is GestureHud.Seek -> (if (hud.deltaMs < 0) Icons.Filled.FastRewind else Icons.Filled.FastForward) to
            PlayerText.seekPreview(hud.deltaMs, hud.targetMs, TimeFormat::formatDuration)
        is GestureHud.Zoom -> Icons.Filled.ZoomIn to stringResource(R.string.playerui_zoom_factor, hud.scale)
        is GestureHud.Zap -> Icons.Filled.SkipNext to hud.label
    }
    val level = when (hud) {
        is GestureHud.Brightness -> hud.percent
        is GestureHud.Volume -> hud.percent
        else -> null
    }
    HudPill(icon, text, modifier, level = level)
}

/** Hinweis-Pille über dem Video (Scrim + Lichtkante statt Blur); optional mit animiertem Pegel (0..100). */
@Composable
fun HudPill(icon: ImageVector, text: String, modifier: Modifier = Modifier, level: Int? = null) {
    val fraction by animateFloatAsState((level ?: 0) / 100f, tween(120), label = "hudLevel")
    Row(
        modifier
            .videoGlassBar(CircleShape)
            .padding(horizontal = C0reTheme.spacing.l + C0reTheme.spacing.xs, vertical = C0reTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        Icon(icon, contentDescription = null, tint = OnVideo, modifier = Modifier.size(28.dp))
        if (level != null) {
            Box(
                Modifier
                    .size(width = 96.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(OnVideoColors.ProgressTrack),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .graphicsLayer { scaleX = fraction.coerceIn(0f, 1f); transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f) }
                        .fillMaxWidth()
                        .background(OnVideoColors.Accent),
                )
            }
        }
        Text(text, color = OnVideo, style = MaterialTheme.typography.titleMedium.tabularNumbers())
    }
}

/** Zap-Vorschau: Glas-Karte mit Zielsender und laufender Sendung. */
@Composable
private fun ZapPreviewCard(hud: GestureHud.Zap, modifier: Modifier = Modifier) {
    Row(
        modifier
            .widthIn(max = 360.dp)
            .videoGlassBar()
            .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        Icon(
            if (hud.step > 0) Icons.Filled.SkipNext else Icons.Filled.SkipPrevious,
            contentDescription = null,
            tint = OnVideoColors.Accent,
            modifier = Modifier.size(28.dp),
        )
        Column {
            Text(hud.label, color = OnVideo, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            hud.nowTitle?.let {
                Text(it, color = OnVideoMuted, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun ReconnectBanner(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .videoGlassBar(CircleShape)
            .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        CircularProgressIndicator(color = OnVideo, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(
            text,
            color = OnVideo,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Fehlerkarte auf Glas (ohne Rot; Icon + Text, deckende Fallback-Fläche – über Video wird nicht geblurrt). */
@Composable
fun ErrorCard(
    message: String,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    retryFocusRequester: FocusRequester = remember { FocusRequester() },
    /** Bietet bei nicht abspielbaren Streams an, sie in einer anderen App zu öffnen (`null` = kein Angebot). */
    onOpenExternal: (() -> Unit)? = null,
) {
    GlassCard(
        modifier = modifier
            .padding(C0reTheme.spacing.xl)
            .widthIn(max = 440.dp),
        thickness = GlassThickness.Thick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(C0reTheme.spacing.xl),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.playerui_playback_impossible), style = MaterialTheme.typography.titleMedium)
            }
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            onOpenExternal?.let { open ->
                GlassButton(onClick = open, style = GlassButtonStyle.Ghost) { Text(stringResource(R.string.playerui_external_open)) }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m, Alignment.End),
            ) {
                GlassButton(onClick = onBack, style = GlassButtonStyle.Secondary) { Text(stringResource(R.string.playerui_back)) }
                GlassButton(
                    onClick = onRetry,
                    modifier = Modifier.focusRequester(retryFocusRequester),
                ) { Text(stringResource(R.string.playerui_retry)) }
            }
        }
    }
}
