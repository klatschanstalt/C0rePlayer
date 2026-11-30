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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.player.engine.PlayerUiState
import com.c0replayer.feature.playerui.PlayerText
import com.c0replayer.feature.playerui.gesture.GestureHud
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.feature.playerui.R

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
)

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
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Verläufe für Lesbarkeit
        Box(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            TopBar(playback, title, subtitle, actions.onBack)
        }

        if (playback.errorMessage == null) {
            CenterControls(
                isPlaying = playback.isPlaying,
                isBuffering = playback.isBuffering,
                showSeek = !playback.isLive,
                seekIncrementMs = seekIncrementMs,
                actions = actions,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (playback.isLive) {
                LiveInfo(nowProgram, nextProgram, nowMs)
            } else {
                SeekBar(playback, actions)
            }
            ActionRow(aspectLabel, castAvailable, isCasting, actions)
        }
    }
}

@Composable
private fun TopBar(playback: PlayerUiState, title: String, subtitle: String?, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.playerui_back), tint = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (playback.isLive) LiveBadge()
                Text(
                    title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Surface(color = Color(0xFFD32F2F), shape = RoundedCornerShape(4.dp), modifier = modifier) {
        Text(
            stringResource(R.string.playerui_live_badge),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CenterControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    showSeek: Boolean,
    seekIncrementMs: Long,
    actions: OverlayActions,
    modifier: Modifier = Modifier,
) {
    val seconds = seekIncrementMs / 1000
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        val zap = actions.onZap
        if (!showSeek && zap != null) {
            IconButton(onClick = { zap(-1) }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.playerui_previous_channel), tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }
        if (showSeek) {
            IconButton(onClick = { actions.onSeekBy(-seekIncrementMs) }, modifier = Modifier.size(56.dp)) {
                Icon(
                    if (seconds == 10L) Icons.Filled.Replay10 else Icons.Filled.FastRewind,
                    contentDescription = pluralStringResource(R.plurals.playerui_seek_back, seconds.toInt(), seconds.toInt()),
                    tint = Color.White,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Box(contentAlignment = Alignment.Center) {
            IconButton(
                onClick = actions.onTogglePlay,
                modifier = Modifier
                    .size(72.dp)
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(36.dp)),
            ) {
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(if (isPlaying) R.string.playerui_pause else R.string.playerui_play),
                    tint = Color.White,
                    modifier = Modifier.size(48.dp),
                )
            }
            if (isBuffering) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(80.dp), strokeWidth = 3.dp)
        }
        if (showSeek) {
            IconButton(onClick = { actions.onSeekBy(seekIncrementMs) }, modifier = Modifier.size(56.dp)) {
                Icon(
                    if (seconds == 10L) Icons.Filled.Forward10 else Icons.Filled.FastForward,
                    contentDescription = pluralStringResource(R.plurals.playerui_seek_forward, seconds.toInt(), seconds.toInt()),
                    tint = Color.White,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        if (!showSeek && zap != null) {
            IconButton(onClick = { zap(1) }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.playerui_next_channel), tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }
    }
}

@Composable
private fun SeekBar(playback: PlayerUiState, actions: OverlayActions) {
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    val duration = playback.durationMs.coerceAtLeast(0)
    val position = dragPosition?.toLong() ?: playback.positionMs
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
                thumbColor = Color.White,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
            ),
        )
        Row(Modifier.fillMaxWidth()) {
            Text(TimeFormat.formatDuration(position), color = Color.White, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight(1f))
            Text(
                if (duration > 0) TimeFormat.formatDuration(duration) else "--:--",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun LiveInfo(now: EpgProgram?, next: EpgProgram?, nowMs: Long) {
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { LocalizedTimeFormat.time(locale) }
    fun time(ms: Long) = LocalizedTimeFormat.format(timeFormat, ms)
    fun span(p: EpgProgram) = "${time(p.startMs)} – ${time(p.endMs)}"
    Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (now == null && next == null) {
            Text(stringResource(R.string.playerui_no_epg), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
        }
        now?.let { program ->
            Text(
                stringResource(R.string.playerui_epg_now, program.title),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(
                    progress = { TimeFormat.progress(program.startMs, program.endMs, nowMs) },
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.3f),
                )
                Text(span(program), color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
            }
        }
        next?.let { program ->
            Text(
                stringResource(R.string.playerui_epg_next, time(program.startMs), program.title),
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActionRow(aspectLabel: String, castAvailable: Boolean, isCasting: Boolean, actions: OverlayActions) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionIcon(Icons.Filled.Subtitles, stringResource(R.string.playerui_tracks), actions.onOpenTracks)
        ActionIcon(Icons.Filled.GraphicEq, stringResource(R.string.playerui_audio_delay), actions.onOpenAudioDelay)
        ActionIcon(Icons.Filled.AspectRatio, stringResource(R.string.playerui_aspect_ratio, aspectLabel), actions.onCycleAspect)
        ActionIcon(Icons.Filled.PictureInPictureAlt, stringResource(R.string.playerui_pip), actions.onEnterPip)
        ActionIcon(Icons.Filled.GridView, stringResource(R.string.playerui_multiview), actions.onOpenMultiView)
        if (castAvailable) CastButton(isCasting = isCasting)
    }
}

@Composable
private fun ActionIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, contentDescription = description, tint = Color.White) }
}

/** Zentrale Anzeige während einer Geste (Helligkeit, Lautstärke, Spulziel) oder eines kurzen Hinweises. */
@Composable
fun GestureHudView(hud: GestureHud, modifier: Modifier = Modifier) {
    val (icon, text) = when (hud) {
        is GestureHud.Brightness -> Icons.Filled.BrightnessMedium to stringResource(R.string.playerui_percent, hud.percent)
        is GestureHud.Volume -> Icons.AutoMirrored.Filled.VolumeUp to stringResource(R.string.playerui_percent, hud.percent)
        is GestureHud.Seek -> (if (hud.deltaMs < 0) Icons.Filled.FastRewind else Icons.Filled.FastForward) to
            PlayerText.seekPreview(hud.deltaMs, hud.targetMs, TimeFormat::formatDuration)
        is GestureHud.Zap -> (if (hud.step > 0) Icons.Filled.SkipNext else Icons.Filled.SkipPrevious) to hud.label
    }
    HudPill(icon, text, modifier)
}

@Composable
fun HudPill(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Surface(color = Color.Black.copy(alpha = 0.7f), shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun ReconnectBanner(attempt: Int, modifier: Modifier = Modifier) {
    Surface(color = Color.Black.copy(alpha = 0.75f), shape = RoundedCornerShape(20.dp), modifier = modifier) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(
                stringResource(R.string.playerui_reconnecting, attempt),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
fun ErrorCard(message: String, onRetry: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .padding(24.dp)
            .widthIn(max = 420.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(stringResource(R.string.playerui_playback_impossible), style = MaterialTheme.typography.titleMedium)
            }
            Text(message, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                OutlinedButton(onClick = onBack) { Text(stringResource(R.string.playerui_back)) }
                Button(onClick = onRetry) { Text(stringResource(R.string.playerui_retry)) }
            }
        }
    }
}
