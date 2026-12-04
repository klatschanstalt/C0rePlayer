package com.c0replayer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.icons.C0reIcons
import androidx.compose.material3.Text
import com.c0replayer.core.designsystem.theme.OnVideoColors
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTapGestures
import com.c0replayer.core.model.Channel
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.Playback
import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.mpv.PlayerState
import com.c0replayer.desktop.mpv.RenderMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private const val SLOT_COUNT = 4
private val closeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private const val MAX_LIST = 300

private class Slot(val channel: Channel, val player: MpvPlayer?, val error: String?)

/**
 * 2×2-Multi-View mit bis zu 4 Live-Sendern. Ton nur auf der fokussierten Kachel; Slot 0 bis 1080p,
 * weitere Slots auf 540p begrenzt und mit reduziertem Schleifenfilter (Hardware-/CPU-Schutz).
 */
@Composable
fun MultiViewScreen(
    graph: AppGraph,
    lib: Result<LibMpv>,
    texts: Texts,
    initial: List<Channel>,
    onClose: () -> Unit,
) {
    val slots = remember { mutableStateListOf<Slot?>(null, null, null, null) }
    var focused by remember { mutableStateOf(0) }
    var maximized by remember { mutableStateOf<Int?>(null) }
    var picking by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val playback = remember(graph) { Playback(graph) }
    val focusRequester = remember { FocusRequester() }

    // Pro Slot laufender Startvorgang; release() bricht ihn ab, damit kein spaeter Player in einen freien Slot faellt.
    val jobs = remember { arrayOfNulls<Job>(SLOT_COUNT) }

    fun release(index: Int) {
        jobs[index]?.cancel()
        jobs[index] = null
        val old = slots[index]?.player
        slots[index] = null
        if (old != null) closeScope.launch { runCatching { old.close() } }
    }

    fun assign(index: Int, channel: Channel) {
        release(index)
        lateinit var job: Job
        job = scope.launch {
            val mpv = lib.getOrNull()
            if (mpv == null) {
                slots[index] = Slot(channel, null, texts.libMissing)
                return@launch
            }
            val request = playback.forChannel(channel)
            if (request == null) {
                slots[index] = Slot(channel, null, texts.multiViewResolveFailed)
                return@launch
            }
            // Erzeugen auf IO (nie im UI-Thread); nicht abbrechbar, damit der Player nie verloren geht.
            val result = withContext(Dispatchers.IO + NonCancellable) {
                runCatching { MpvPlayer(mpv, RenderMode.Software, null, lowResource = index > 0) }
            }
            val player = result.getOrNull()
            // Slot inzwischen freigegeben oder ersetzt: spaet fertig gewordenen Player sofort schliessen.
            if (!job.isActive || jobs[index] !== job) {
                if (player != null) closeScope.launch { runCatching { player.close() } }
                return@launch
            }
            if (player == null) {
                slots[index] = Slot(channel, null, result.exceptionOrNull()?.message ?: texts.multiViewResolveFailed)
                return@launch
            }
            if (index > 0) {
                player.setProperty("vf", "lavfi=[scale=-2:min(ih\\,540)]")
                player.setProperty("vd-lavc-skiploopfilter", "all")
            }
            player.setProperty("mute", if (index == focused) "no" else "yes")
            slots[index] = Slot(channel, player, null)
            player.load(request.url, request.userAgent, request.referrer, 0.0)
        }
        jobs[index] = job
    }

    LaunchedEffect(Unit) {
        initial.take(SLOT_COUNT).forEachIndexed { i, c -> assign(i, c) }
        focusRequester.requestFocus()
    }
    LaunchedEffect(focused) {
        slots.forEachIndexed { i, s -> s?.player?.setProperty("mute", if (i == focused) "no" else "yes") }
    }
    DisposableEffect(Unit) {
        onDispose { for (i in 0 until SLOT_COUNT) release(i) }
    }

    Column(
        Modifier.fillMaxSize().background(Color.Black).focusRequester(focusRequester).focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown || picking != null) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.Escape -> if (maximized != null) maximized = null else onClose()
                    Key.Enter, Key.NumPadEnter -> maximized = if (maximized == null) focused else null
                    Key.One -> focused = 0
                    Key.Two -> focused = 1
                    Key.Three -> focused = 2
                    Key.Four -> focused = 3
                    else -> return@onPreviewKeyEvent false
                }
                true
            },
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("← ${texts.back}", color = OnVideoColors.Content) }
            Text(texts.multiView, color = OnVideoColors.Content, style = MaterialTheme.typography.titleMedium)
            Box(Modifier.weight(1f))
            Text(texts.multiViewHint, color = OnVideoColors.ContentSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val max = maximized
        @Composable
        fun tile(i: Int, modifier: Modifier) = Tile(
            index = i,
            slot = slots[i],
            focused = focused == i,
            texts = texts,
            modifier = modifier,
            onFocus = { focused = i },
            onToggleMax = { focused = i; maximized = if (maximized == null) i else null },
            onPick = { picking = i },
            onRemove = { release(i) },
        )
        if (max != null) {
            tile(max, Modifier.weight(1f).fillMaxWidth())
        } else {
            for (row in 0 until 2) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (col in 0 until 2) tile(row * 2 + col, Modifier.weight(1f).fillMaxSize())
                }
                if (row == 0) Box(Modifier.height(2.dp))
            }
        }
    }

    picking?.let { index ->
        ChannelPickerDialog(
            graph = graph,
            texts = texts,
            onDismiss = { picking = null },
            onPick = { channel ->
                picking = null
                focused = index
                assign(index, channel)
            },
        )
    }
}

@Composable
private fun Tile(
    index: Int,
    slot: Slot?,
    focused: Boolean,
    texts: Texts,
    modifier: Modifier,
    onFocus: () -> Unit,
    onToggleMax: () -> Unit,
    onPick: () -> Unit,
    onRemove: () -> Unit,
) {
    val player = slot?.player
    val state by (player?.state ?: remember(player) { MutableStateFlow(PlayerState()) }).collectAsState()
    val border = if (focused) MaterialTheme.colorScheme.primary else OnVideoColors.ProgressTrack
    Box(
        modifier.background(Color(0xFF0A0A0A)).border(2.dp, border)
            .pointerInput(index) { detectTapGestures(onTap = { onFocus() }, onDoubleTap = { onToggleMax() }) },
    ) {
        if (slot == null) {
            TextButton(onClick = onPick, modifier = Modifier.align(Alignment.Center)) { Text("+  ${texts.addChannel}", color = OnVideoColors.Accent) }
            return@Box
        }
        player?.softwareRenderer?.let { SoftwareCanvas(it, Modifier.fillMaxSize()) }
        val error = slot.error ?: state.error
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center).padding(8.dp))
        } else if (player != null && (state.buffering || !state.loaded)) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = OnVideoColors.Accent)
        }
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().background(OnVideoColors.Scrim),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${index + 1}  ${slot.channel.name}" + if (focused) "  🔊" else "",
                color = OnVideoColors.Content, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            TextButton(onClick = onPick) { Text("⇄", color = OnVideoColors.Content) }
            TextButton(onClick = onRemove) { Text("✕", color = OnVideoColors.Content) }
        }
    }
}

@Composable
private fun ChannelPickerDialog(graph: AppGraph, texts: Texts, onDismiss: () -> Unit, onPick: (Channel) -> Unit) {
    val channels by graph.live.visibleChannels().collectAsState(emptyList())
    var query by remember { mutableStateOf("") }
    val filtered = remember(channels, query) {
        val q = query.trim()
        (if (q.isEmpty()) channels else channels.filter { it.name.contains(q, ignoreCase = true) }).take(MAX_LIST)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(texts.chooseChannel) },
        text = {
            Column {
                GlassTextField(value = query, onValueChange = { query = it }, placeholder = texts.filter, leadingIcon = C0reIcons.Search, modifier = Modifier.fillMaxWidth())
                if (filtered.isEmpty()) {
                    Text(texts.noChannelsFound, modifier = Modifier.padding(top = 12.dp))
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                        items(filtered, key = { it.id }) { c ->
                            Text(
                                c.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth().clickable { onPick(c) }.padding(vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(texts.cancel) } },
    )
}
