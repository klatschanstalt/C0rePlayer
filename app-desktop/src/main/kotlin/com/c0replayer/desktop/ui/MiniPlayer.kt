package com.c0replayer.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.c0replayer.core.designsystem.theme.OnVideoColors
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.ui.window.rememberWindowState
import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.mpv.PlayerState
import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.mpv.SoftwareRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zeichnet das Software-Videobild (Seitenverhältnis erhalten) und meldet die Fläche an den Renderer. */
@Composable
internal fun SoftwareCanvas(renderer: SoftwareRenderer, modifier: Modifier = Modifier) {
    Canvas(modifier.onSizeChanged { renderer.setSurfaceSize(it.width, it.height) }) {
        renderer.frameNumber
        val image = renderer.image
        if (image != null) {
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

private val miniCloseScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Desktop-Bild-im-Bild: kleines, verschiebbares Fenster, immer im Vordergrund, mit eigenem Software-Player. */
@Composable
fun MiniPlayerWindow(
    request: PlaybackRequest,
    lib: Result<LibMpv>,
    texts: Texts,
    onClose: () -> Unit,
    onExpand: (positionMs: Long) -> Unit,
) {
    val mpv = lib.getOrNull()
    var player by remember(request, mpv) { mutableStateOf<MpvPlayer?>(null) }
    var startError by remember(request, mpv) { mutableStateOf<String?>(null) }
    // Erzeugen (mpv_create/initialize) nie im UI-Thread.
    LaunchedEffect(request, mpv) {
        if (mpv == null) return@LaunchedEffect
        val created = try {
            withContext(Dispatchers.IO + NonCancellable) { MpvPlayer(mpv, RenderMode.Software, null) }
        } catch (t: Throwable) {
            startError = t.message ?: t::class.simpleName
            return@LaunchedEffect
        }
        if (!isActive) {
            miniCloseScope.launch { runCatching { created.close() } }
            return@LaunchedEffect
        }
        player = created
        MiniPlayerProbe.player = created
        created.load(request.url, request.userAgent, request.referrer, request.startPositionMs / 1000.0)
    }
    DisposableEffect(player) {
        val current = player
        onDispose {
            if (MiniPlayerProbe.player === current) MiniPlayerProbe.player = null
            if (current != null) miniCloseScope.launch { runCatching { current.close() } }
        }
    }
    val state by (player?.state ?: remember { MutableStateFlow(PlayerState()) }).collectAsState()
    var hover by remember { mutableStateOf(true) }
    val windowState = rememberWindowState(size = DpSize(480.dp, 270.dp))

    Window(
        onCloseRequest = onClose,
        state = windowState,
        title = request.title,
        alwaysOnTop = true,
        undecorated = true,
        resizable = true,
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            player?.softwareRenderer?.let { SoftwareCanvas(it, Modifier.fillMaxSize()) }
            val error = if (mpv == null) texts.libMissing else startError ?: state.error
            if (error != null) {
                Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center).padding(8.dp))
            }
            val light = OnVideoColors.Content
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(OnVideoColors.Scrim)) {
                WindowDraggableArea {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Text(
                            request.title, color = light, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(OnVideoColors.Scrim),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                TextButton(onClick = { player?.togglePause() }) { Text(if (state.paused) "▶" else "❚❚", color = light) }
                TextButton(onClick = { player?.changeVolume(-5) }) { Text("🔉", color = light) }
                Text("${state.volume} %", color = light, style = MaterialTheme.typography.labelMedium)
                TextButton(onClick = { player?.changeVolume(5) }) { Text("🔊", color = light) }
                Box(Modifier.weight(1f))
                TextButton(onClick = { onExpand((state.positionSec * 1000).toLong()) }) { Text(texts.expand, color = light) }
                TextButton(onClick = onClose) { Text("✕", color = light) }
            }
        }
    }
}

/** Diagnose-Zugang für den Windows-E2E-Test (`--e2e-test`): aktiver Miniplayer-Player. */
internal object MiniPlayerProbe {
    @Volatile
    var player: MpvPlayer? = null
}
