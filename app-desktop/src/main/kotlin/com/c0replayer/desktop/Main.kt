package com.c0replayer.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.mpv.PlayerState
import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.mpv.SoftwareRenderer
import com.sun.jna.Native
import kotlinx.coroutines.delay
import java.awt.Canvas
import java.io.File
import kotlin.system.exitProcess

private val C0reColors = darkColorScheme(
    primary = Color(0xFF3D8BFF),
    onPrimary = Color.White,
    secondary = Color(0xFF7DB8FF),
    background = Color(0xFF05070D),
    surface = Color(0xFF0A1224),
    onSurface = Color(0xFFE8F2FF),
    onBackground = Color(0xFFE8F2FF),
)

fun main(args: Array<String>) {
    args.firstOrNull { it == "--self-test" || it.startsWith("--self-test=") }?.let { arg ->
        exitProcess(SelfTest.run(arg.substringAfter('=', "").takeIf(String::isNotEmpty)?.let(::File)))
    }
    runApp()
}

private fun runApp() = application {
    val strings = remember { Strings.forLocale() }
    val windowState = rememberWindowState(size = DpSize(1280.dp, 760.dp))
    val controller = remember { PlayerController() }
    Window(
        onCloseRequest = {
            controller.release()
            exitApplication()
        },
        title = strings.windowTitle,
        state = windowState,
        onPreviewKeyEvent = { controller.handleKey(it, windowState) },
    ) {
        MaterialTheme(colorScheme = C0reColors) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                App(controller, windowState, strings)
            }
        }
    }
}

/** Hält libmpv, den aktiven Player und das native Videofenster (für [RenderMode.Native]). */
class PlayerController {
    val lib: Result<LibMpv> = runCatching { LibMpv.load() }
    var player: MpvPlayer? by mutableStateOf(null)
        private set
    var mode: RenderMode by mutableStateOf(RenderMode.Software)
        private set
    var textFieldFocused = false
    val nativeCanvas: Canvas by lazy { Canvas().apply { background = java.awt.Color.BLACK } }

    fun switchMode(newMode: RenderMode) {
        if (newMode == mode) return
        release()
        mode = newMode
    }

    /** Erzeugt bei Bedarf einen Player für den aktuellen Modus und lädt [input]. */
    fun play(input: String) {
        val mpv = lib.getOrNull() ?: return
        val current = player ?: run {
            val windowId = if (mode == RenderMode.Native) {
                check(nativeCanvas.isDisplayable) { "video window not ready" }
                Native.getComponentID(nativeCanvas)
            } else {
                null
            }
            MpvPlayer(mpv, mode, windowId).also { player = it }
        }
        current.load(input)
    }

    fun release() {
        player?.close()
        player = null
    }

    fun handleKey(event: KeyEvent, windowState: WindowState): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        if (event.key == Key.Escape && windowState.placement == WindowPlacement.Fullscreen) {
            windowState.placement = WindowPlacement.Floating
            return true
        }
        if (textFieldFocused) return false
        val p = player
        when (event.key) {
            Key.F, Key.F11 -> windowState.toggleFullscreen()
            Key.Spacebar -> p?.togglePause()
            Key.DirectionLeft -> p?.seekRelative(-10)
            Key.DirectionRight -> p?.seekRelative(10)
            Key.DirectionUp -> p?.changeVolume(5)
            Key.DirectionDown -> p?.changeVolume(-5)
            Key.A -> p?.cycleAudio()
            Key.S -> p?.cycleSubtitles()
            else -> return false
        }
        return true
    }
}

private fun WindowState.toggleFullscreen() {
    placement = if (placement == WindowPlacement.Fullscreen) WindowPlacement.Floating else WindowPlacement.Fullscreen
}

@Composable
private fun App(controller: PlayerController, windowState: WindowState, strings: Strings) {
    var url by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }
    val fullscreen = windowState.placement == WindowPlacement.Fullscreen
    val player = controller.player
    val state by (player?.state ?: remember { kotlinx.coroutines.flow.MutableStateFlow(PlayerState()) }).collectAsState()
    val libError = controller.lib.exceptionOrNull()

    DisposableEffect(Unit) { onDispose { controller.release() } }

    fun startPlayback() {
        val normalized = normalizeMediaInput(url)
        if (normalized == null) {
            inputError = strings.invalidInput
            return
        }
        inputError = null
        runCatching { controller.play(normalized) }.onFailure { inputError = it.message }
    }

    Column(Modifier.fillMaxSize()) {
        if (!fullscreen) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = { Text(strings.urlPlaceholder) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                        .onFocusChanged { controller.textFieldFocused = it.isFocused }
                        .onPreviewKeyEvent {
                            if (it.type == KeyEventType.KeyDown && it.key == Key.Enter) {
                                startPlayback()
                                true
                            } else {
                                false
                            }
                        },
                )
                Button(onClick = ::startPlayback, enabled = libError == null) { Text(strings.play) }
                FilterChip(
                    selected = controller.mode == RenderMode.Software,
                    onClick = { controller.switchMode(RenderMode.Software) },
                    label = { Text(strings.modeSoftware) },
                )
                FilterChip(
                    selected = controller.mode == RenderMode.Native,
                    onClick = { controller.switchMode(RenderMode.Native) },
                    label = { Text(strings.modeNative) },
                )
            }
            val message = when {
                libError != null -> "${strings.libMissing} (${libError.message})"
                inputError != null -> inputError
                state.error != null -> state.error
                else -> null
            }
            if (message != null) {
                Text(
                    message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
            when (controller.mode) {
                RenderMode.Software -> SoftwareVideo(player?.softwareRenderer, state, controller, windowState, strings)
                RenderMode.Native -> SwingPanel(
                    factory = { controller.nativeCanvas },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (player == null) {
                Text(
                    strings.emptyHint,
                    color = Color(0xB8FFFFFF),
                    modifier = Modifier.align(Alignment.Center),
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (controller.mode == RenderMode.Native && player != null) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Controls(player, state, windowState, strings, null)
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SoftwareVideo(
    renderer: SoftwareRenderer?,
    state: PlayerState,
    controller: PlayerController,
    windowState: WindowState,
    strings: Strings,
) {
    var lastMove by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            now = System.currentTimeMillis()
        }
    }
    val controlsVisible = state.paused || !state.loaded || now - lastMove < CONTROLS_TIMEOUT_MS

    Box(
        Modifier.fillMaxSize().onPointerEvent(PointerEventType.Move) {
            lastMove = System.currentTimeMillis()
            now = lastMove
        },
    ) {
        if (renderer != null) {
            Canvas(Modifier.fillMaxSize().onSizeChanged { renderer.setSurfaceSize(it.width, it.height) }) {
                renderer.frameNumber
                val image = renderer.image
                if (image != null) {
                    drawImage(image, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                    renderer.onFrameDrawn()
                }
            }
        }
        if (state.buffering && state.error == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
        val player = controller.player
        AnimatedVisibility(
            visible = controlsVisible && player != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))),
            ) {
                if (player != null) Controls(player, state, windowState, strings, renderer)
            }
        }
    }
}

@Composable
private fun Controls(
    player: MpvPlayer,
    state: PlayerState,
    windowState: WindowState,
    strings: Strings,
    renderer: SoftwareRenderer?,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val textColor = Color(0xFFE8F2FF)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (state.durationSec > 0) {
            Slider(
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
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = player::togglePause) { Text(if (state.paused) "▶" else "❚❚", color = textColor) }
            TextButton(onClick = { player.seekRelative(-10) }) { Text("−10 s", color = textColor) }
            TextButton(onClick = { player.seekRelative(10) }) { Text("+10 s", color = textColor) }
            Text(
                if (state.durationSec > 0) "${formatTime(state.positionSec)} / ${formatTime(state.durationSec)}" else "LIVE",
                color = textColor,
            )
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = { player.changeVolume(-5) }) { Text("🔉", color = textColor) }
            Text("${state.volume} %", color = textColor)
            TextButton(onClick = { player.changeVolume(5) }) { Text("🔊", color = textColor) }
            TextButton(onClick = player::cycleAudio) { Text("${strings.audio}: ${state.audioTrack ?: "–"}", color = textColor) }
            TextButton(onClick = player::cycleSubtitles) {
                Text("${strings.subtitles}: ${state.subtitleTrack ?: "–"}", color = textColor)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { windowState.toggleFullscreen() }) {
                Text(
                    if (windowState.placement == WindowPlacement.Fullscreen) strings.exitFullscreen else strings.fullscreen,
                    color = textColor,
                )
            }
        }
        val info = listOfNotNull(
            state.title,
            state.videoSize,
            state.fps?.let { "$it fps" },
            state.hwdec?.takeIf { it != "no" }?.let { "hwdec $it" },
            renderer?.let { "${strings.frames} ${it.stats}" },
        ).joinToString("  ·  ")
        Text(
            if (info.isEmpty()) strings.shortcuts else "$info\n${strings.shortcuts}",
            color = Color(0xB8FFFFFF),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val CONTROLS_TIMEOUT_MS = 3_000L
