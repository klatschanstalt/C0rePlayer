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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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

/** Inhaltsfarben des Overlays: liegt immer auf Video bzw. Schwarz, daher themenunabhängig hell. */
private val OnVideo = Color.White
private val OnVideoMuted = Color.White.copy(alpha = 0.75f)
private val ControlContainer = Color.White.copy(alpha = 0.14f)
private val ControlContainerEmphasized = Color.White.copy(alpha = 0.22f)

/** Aufnahme läuft: Live-Rot des Designsystems (Badge-Fläche, AA-Kontrast mit Weiß). */
private val RecordingContainer = Color(0xFFD3203A)

/**
 * Zustandsloses Player-Overlay. Bewusst ohne Blur: Haze kann den Inhalt einer SurfaceView (Video) nicht unscharf
 * zeichnen; Lesbarkeit entsteht über Scrims (Verläufe) oben und unten. Glas (Fallback-Fläche) nur für Karten/Sheets.
 *
 * @param playPauseFocusRequester Startfokus für D-Pad/Fernbedienung.
 * @param animated `false` für deterministische Screenshots (Live-Badge pulsiert nicht).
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
) {
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = C0reTheme.spacing.s, vertical = C0reTheme.spacing.s)
                .padding(bottom = C0reTheme.spacing.xl),
        ) {
            TopBar(isLive = playback.isLive, title = title, subtitle = subtitle, onBack = actions.onBack, animated = animated)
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
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                .padding(top = C0reTheme.spacing.xxl)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s),
            verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
        ) {
            if (playback.isLive) {
                LiveInfo(nowProgram, nextProgram, nowMs)
            } else {
                SeekBar(playback, seekIncrementMs, actions)
            }
            ActionRow(aspectLabel, castAvailable, isCasting, actions, isRecording)
        }
    }
}

@Composable
private fun TopBar(isLive: Boolean, title: String, subtitle: String?, onBack: () -> Unit, animated: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
        OverlayIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            description = stringResource(R.string.playerui_back),
            onClick = onBack,
            size = 48.dp,
            iconSize = 24.dp,
            container = Color.Transparent,
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                if (isLive) LiveBadge(text = stringResource(R.string.playerui_live_badge), pulsing = animated)
                Text(
                    title,
                    color = OnVideo,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    color = OnVideoMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
            OverlayIconButton(
                icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                description = stringResource(if (isPlaying) R.string.playerui_pause else R.string.playerui_play),
                onClick = actions.onTogglePlay,
                size = 80.dp,
                iconSize = 48.dp,
                container = ControlContainerEmphasized,
                focusRequester = playPauseFocusRequester,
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

/** Runder Overlay-Button mit sichtbarem D-Pad-Fokus (Rahmen + leichte Vergrößerung aus dem Designsystem). */
@Composable
private fun OverlayIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Dp = 60.dp,
    iconSize: Dp = 34.dp,
    container: Color = ControlContainer,
    focusRequester: FocusRequester? = null,
) {
    val requester = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .c0reFocusIndication(shape = CircleShape)
            .then(requester)
            .size(size)
            .background(container, CircleShape),
    ) {
        Icon(icon, contentDescription = description, tint = OnVideo, modifier = Modifier.size(iconSize))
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
    Column {
        Slider(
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
            colors = SliderDefaults.colors(
                thumbColor = OnVideo,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
            ),
            modifier = Modifier
                .c0reFocusIndication(shape = MaterialTheme.shapes.small, focusedScale = 1f)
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
            Text(positionText, color = OnVideo, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.weight(1f))
            Text(durationText, color = OnVideo, style = MaterialTheme.typography.labelLarge)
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
                    trackColor = Color.White.copy(alpha = 0.3f),
                )
                Text(span(program), color = OnVideoMuted, style = MaterialTheme.typography.labelMedium)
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
private fun ActionRow(aspectLabel: String, castAvailable: Boolean, isCasting: Boolean, actions: OverlayActions, isRecording: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.onToggleRecording?.let { toggle ->
            OverlayIconButton(
                icon = if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                description = stringResource(if (isRecording) R.string.playerui_record_stop else R.string.playerui_record_start),
                onClick = toggle,
                size = 48.dp,
                iconSize = 24.dp,
                container = if (isRecording) RecordingContainer else ControlContainer,
            )
        }
        actions.onRecallLastChannel?.let { ActionIcon(Icons.Filled.SwapHoriz, stringResource(R.string.playerui_last_channel), it) }
        actions.onOpenPlaybackMenu?.let { ActionIcon(Icons.Filled.Tune, stringResource(R.string.playerui_playback_menu), it) }
        ActionIcon(Icons.Filled.Subtitles, stringResource(R.string.playerui_tracks), actions.onOpenTracks)
        ActionIcon(Icons.Filled.GraphicEq, stringResource(R.string.playerui_audio_delay), actions.onOpenAudioDelay)
        ActionIcon(Icons.Filled.AspectRatio, stringResource(R.string.playerui_aspect_ratio, aspectLabel), actions.onCycleAspect)
        ActionIcon(Icons.Filled.PictureInPictureAlt, stringResource(R.string.playerui_pip), actions.onEnterPip)
        ActionIcon(Icons.Filled.GridView, stringResource(R.string.playerui_multiview), actions.onOpenMultiView)
        actions.onToggleStats?.let { ActionIcon(Icons.Filled.Info, stringResource(R.string.playerui_stats_title), it) }
        if (castAvailable) {
            CastButton(
                isCasting = isCasting,
                modifier = Modifier
                    .c0reFocusIndication(shape = CircleShape)
                    .size(48.dp)
                    .background(ControlContainer, CircleShape),
            )
        }
    }
}

@Composable
private fun ActionIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    OverlayIconButton(icon = icon, description = description, onClick = onClick, size = 48.dp, iconSize = 24.dp)
}

/** Zentrale Anzeige während einer Geste (Helligkeit, Lautstärke, Spulziel) oder eines kurzen Hinweises. */
@Composable
fun GestureHudView(hud: GestureHud, modifier: Modifier = Modifier) {
    val (icon, text) = when (hud) {
        is GestureHud.Brightness -> Icons.Filled.BrightnessMedium to stringResource(R.string.playerui_percent, hud.percent)
        is GestureHud.Volume -> Icons.AutoMirrored.Filled.VolumeUp to stringResource(R.string.playerui_percent, hud.percent)
        is GestureHud.Seek -> (if (hud.deltaMs < 0) Icons.Filled.FastRewind else Icons.Filled.FastForward) to
            PlayerText.seekPreview(hud.deltaMs, hud.targetMs, TimeFormat::formatDuration)
        is GestureHud.Zap -> (if (hud.step > 0) Icons.Filled.SkipNext else Icons.Filled.SkipPrevious) to
            (hud.nowTitle?.let { "${hud.label}\n$it" } ?: hud.label)
        is GestureHud.Zoom -> Icons.Filled.ZoomIn to stringResource(R.string.playerui_zoom_factor, hud.scale)
    }
    HudPill(icon, text, modifier)
}

/** Hinweis-Pille über dem Video (halbtransparent statt Blur, siehe [PlayerOverlay]). */
@Composable
fun HudPill(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(Color.Black.copy(alpha = 0.7f), MaterialTheme.shapes.large)
            .padding(horizontal = C0reTheme.spacing.l + C0reTheme.spacing.xs, vertical = C0reTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        Icon(icon, contentDescription = null, tint = OnVideo, modifier = Modifier.size(28.dp))
        Text(text, color = OnVideo, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun ReconnectBanner(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(Color.Black.copy(alpha = 0.75f), CircleShape)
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

/** Fehlerkarte auf Glas (deckende Fallback-Fläche – über Video wird nicht geblurrt). */
@Composable
fun ErrorCard(
    message: String,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    retryFocusRequester: FocusRequester = remember { FocusRequester() },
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
                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(stringResource(R.string.playerui_playback_impossible), style = MaterialTheme.typography.titleMedium)
            }
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m, Alignment.End),
            ) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.c0reFocusIndication(shape = CircleShape),
                ) { Text(stringResource(R.string.playerui_back)) }
                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .c0reFocusIndication(shape = CircleShape)
                        .focusRequester(retryFocusRequester),
                ) { Text(stringResource(R.string.playerui_retry)) }
            }
        }
    }
}
