package com.c0replayer.feature.playerui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.OnVideoColors
import com.c0replayer.core.model.AspectMode
import com.c0replayer.core.player.engine.C0rePlayerManager
import com.c0replayer.core.player.pip.MiniPlayerState
import com.c0replayer.core.player.pip.PlaybackTarget
import com.c0replayer.feature.playerui.components.VideoSurface
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Daten, um die PlayerRoute aus dem Miniplayer wieder zu öffnen (der laufende Stream wird übernommen). */
data class MiniPlayerTarget(
    val channelId: Long?,
    val vodId: Long?,
    val episodeId: Long?,
    val programId: Long?,
    val progressKey: String?,
)

internal fun PlaybackTarget.toMiniTarget() = MiniPlayerTarget(
    channelId = channelId.takeIf { it != 0L },
    vodId = vodId.takeIf { it != 0L },
    episodeId = episodeId.takeIf { it != 0L },
    programId = programId.takeIf { it != 0L },
    progressKey = progressKey,
)

/** Eckpositionen des Miniplayers; Index = Ordinal (für rememberSaveable). */
internal object MiniPlayerLayout {
    /** Breite der Karte: Phone ca. 42 % der Breite, ab 600 dp (Tablet/TV) höchstens 360 dp. */
    fun cardWidthDp(containerWidthDp: Float): Float =
        if (containerWidthDp < 600f) containerWidthDp * 0.42f else minOf(360f, containerWidthDp * 0.42f)

    /** Nächstgelegene Ecke (0 = oben links, 1 = oben rechts, 2 = unten links, 3 = unten rechts) zum Kartenmittelpunkt. */
    fun nearestCorner(centerX: Float, centerY: Float, width: Float, height: Float): Int {
        val right = centerX > width / 2f
        val bottom = centerY > height / 2f
        return (if (bottom) 2 else 0) + (if (right) 1 else 0)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@HiltViewModel
class MiniPlayerViewModel @Inject constructor(
    private val manager: C0rePlayerManager,
    private val miniState: MiniPlayerState,
) : ViewModel() {
    val visible: StateFlow<Boolean> = miniState.miniPlayerVisible
    val player: StateFlow<Player?> = manager.currentPlayer
    val title: StateFlow<String> = manager.state.map { it.request?.title.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")
    val isPlaying: StateFlow<Boolean> = manager.state.map { it.isPlaying || it.isBuffering }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val target: StateFlow<MiniPlayerTarget?> = miniState.activeTarget.map { it?.toMiniTarget() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun togglePlayPause() = manager.togglePlayPause()

    /** Schließen beendet die Wiedergabe. */
    fun close() {
        manager.stop()
        miniState.setActiveTarget(null)
    }
}

/**
 * Schwebender Miniplayer (Liquid-Glass-Karte, 16:9) – zeichnet nichts, solange keine Wiedergabe im Hintergrund läuft.
 * Ziehbar mit Einrasten an den Ecken; Tippen ruft [onExpand] mit dem laufenden Ziel auf.
 * Den Abstand zur Navigationsleiste setzt der Aufrufer über [modifier] (Padding).
 */
@Composable
fun MiniPlayerHost(onExpand: (MiniPlayerTarget) -> Unit, modifier: Modifier = Modifier) {
    val viewModel: MiniPlayerViewModel = hiltViewModel()
    val visible by viewModel.visible.collectAsStateWithLifecycle()
    if (!visible) return
    val player by viewModel.player.collectAsStateWithLifecycle()
    val title by viewModel.title.collectAsStateWithLifecycle()
    val playing by viewModel.isPlaying.collectAsStateWithLifecycle()
    val target by viewModel.target.collectAsStateWithLifecycle()
    MiniPlayerCard(
        player = player,
        title = title,
        playing = playing,
        onExpand = { target?.let(onExpand) },
        onTogglePlay = viewModel::togglePlayPause,
        onClose = viewModel::close,
        modifier = modifier,
    )
}

@Composable
private fun MiniPlayerCard(
    player: Player?,
    title: String,
    playing: Boolean,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val motion = C0reTheme.motion
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(16.dp)
    val marginPx = with(density) { 12.dp.toPx() }
    var corner by rememberSaveable { mutableIntStateOf(3) }
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var cardW by remember { mutableIntStateOf(0) }
    var cardH by remember { mutableIntStateOf(0) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }
        val width = MiniPlayerLayout.cardWidthDp(maxWidth.value).dp

        fun cornerOffset(index: Int): Offset {
            val x = if (index % 2 == 1) containerW - cardW - marginPx else marginPx
            val y = if (index >= 2) containerH - cardH - marginPx else marginPx
            return Offset(x.coerceAtLeast(0f), y.coerceAtLeast(0f))
        }

        LaunchedEffect(containerW, containerH, cardW, cardH) {
            if (cardW > 0) offset.snapTo(cornerOffset(corner))
        }

        GlassSurface(
            state = null,
            shape = shape,
            contentColor = OnVideoColors.Content,
            modifier = Modifier
                .offset { IntOffset(offset.value.x.roundToInt(), offset.value.y.roundToInt()) }
                .width(width)
                .aspectRatio(16f / 9f)
                .onSizeChanged { cardW = it.width; cardH = it.height }
                .pointerInput(containerW, containerH, cardW, cardH) {
                    detectDragGestures(
                        onDrag = { change, delta ->
                            change.consume()
                            scope.launch { offset.snapTo(offset.value + delta) }
                        },
                        onDragEnd = {
                            scope.launch {
                                corner = MiniPlayerLayout.nearestCorner(
                                    offset.value.x + cardW / 2f, offset.value.y + cardH / 2f, containerW, containerH,
                                )
                                offset.animateTo(cornerOffset(corner), motion.spatial())
                            }
                        },
                    )
                }
                .c0reFocusIndication(shape = shape)
                .clip(shape)
                .clickable(role = Role.Button, onClick = onExpand)
                .semantics { contentDescription = title },
        ) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
                VideoSurface(player = player, aspectMode = AspectMode.FIT, subtitleStyle = null, modifier = Modifier.fillMaxSize())
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(OnVideoColors.Scrim)
                        .padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        color = OnVideoColors.Content,
                        style = C0reTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    MiniIconButton(
                        icon = if (playing) C0reIcons.Pause else C0reIcons.Play,
                        description = stringResource(if (playing) R.string.playerui_pause else R.string.playerui_play),
                        onClick = onTogglePlay,
                    )
                    MiniIconButton(C0reIcons.Close, stringResource(R.string.playerui_close), onClose)
                }
            }
        }
    }
}

@Composable
private fun MiniIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .size(36.dp)
            .c0reFocusIndication(shape = shape, borderWidth = 2.dp)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = OnVideoColors.Content, modifier = Modifier.size(20.dp))
    }
}
