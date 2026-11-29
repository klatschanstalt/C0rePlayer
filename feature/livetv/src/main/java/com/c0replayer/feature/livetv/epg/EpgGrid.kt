package com.c0replayer.feature.livetv.epg

import androidx.compose.animation.core.animate
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.feature.livetv.R
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val ROW_HEIGHT = 64.dp
private val HEADER_HEIGHT = 36.dp
private val CHANNEL_COLUMN = 96.dp
private const val DP_PER_MINUTE = 4f

/**
 * 2D-EPG-Raster mit Viewport-Culling:
 * - vertikal virtualisiert über [LazyColumn] (nur sichtbare Senderzeilen werden komponiert),
 * - horizontal werden pro Zeile nur Sendungen im aktuellen Zeit-Chunk (+ Puffer) komponiert,
 * - die eigentliche Scroll-Verschiebung läuft per Offset-Lambda in der Layout-Phase (keine Recomposition).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EpgGrid(
    channels: List<Channel>,
    programs: Map<String, List<EpgProgram>>,
    reminders: Set<Long>,
    timelineStartMs: Long,
    timelineEndMs: Long,
    nowMs: Long,
    onViewportChanged: (firstRow: Int, lastRow: Int, startMs: Long, endMs: Long) -> Unit,
    onProgramClick: (Channel, EpgProgram) -> Unit,
    onProgramLongClick: (Channel, EpgProgram) -> Unit,
    onChannelClick: (Channel) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val pxPerMinute = with(density) { DP_PER_MINUTE.dp.toPx() }
        val rowWidthPx = with(density) { (maxWidth - CHANNEL_COLUMN).toPx() }
        val viewport = remember(timelineStartMs, timelineEndMs, pxPerMinute, rowWidthPx) {
            EpgViewport(timelineStartMs, timelineEndMs, pxPerMinute, rowWidthPx)
        }
        var scrollX by remember(viewport) { mutableFloatStateOf(viewport.scrollFor(nowMs)) }
        val scrollableState = rememberScrollableState { delta ->
            val old = scrollX
            scrollX = viewport.clampScroll(scrollX - delta)
            old - scrollX
        }
        val chunk by remember(viewport) { derivedStateOf { viewport.chunkIndex(scrollX) } }
        val window = remember(chunk, viewport) { viewport.windowForChunk(chunk) }
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()

        LaunchedEffect(listState, viewport, channels.size) {
            snapshotFlow {
                val info = listState.layoutInfo.visibleItemsInfo
                Triple(info.firstOrNull()?.index ?: 0, info.lastOrNull()?.index ?: 0, viewport.windowForChunk(viewport.chunkIndex(scrollX)))
            }.distinctUntilChanged().collect { (first, last, w) -> onViewportChanged(first, last, w.first, w.last) }
        }

        Column(Modifier.fillMaxSize().scrollable(scrollableState, Orientation.Horizontal)) {
            Row(Modifier.fillMaxWidth().height(HEADER_HEIGHT)) {
                Box(Modifier.width(CHANNEL_COLUMN).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TimeHeader(viewport, window, scrollProvider = { scrollX }, modifier = Modifier.weight(1f).fillMaxHeight())
            }
            Box(Modifier.weight(1f)) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    items(channels, key = { it.id }) { channel ->
                        Row(Modifier.fillMaxWidth().height(ROW_HEIGHT)) {
                            ChannelCell(channel, Modifier.width(CHANNEL_COLUMN).fillMaxHeight()) { onChannelClick(channel) }
                            ProgramRow(
                                channel = channel,
                                programs = channel.epgChannelId?.let { programs[it] }.orEmpty(),
                                viewport = viewport,
                                window = window,
                                nowMs = nowMs,
                                reminders = reminders,
                                scrollProvider = { scrollX },
                                onClick = onProgramClick,
                                onLongClick = onProgramLongClick,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
                NowLine(viewport, nowMs, scrollProvider = { scrollX }, startPadding = CHANNEL_COLUMN)
                SmallFloatingActionButton(
                    onClick = {
                        scope.launch {
                            animate(scrollX, viewport.scrollFor(nowMs)) { value, _ -> scrollX = value }
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                ) { Text(stringResource(R.string.livetv_epg_now), modifier = Modifier.padding(horizontal = 12.dp)) }
            }
        }
    }
}

@Composable
private fun TimeHeader(viewport: EpgViewport, window: LongRange, scrollProvider: () -> Float, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { LocalizedTimeFormat.time(locale) }
    val tickMs = 30 * 60_000L
    val firstTick = window.first - Math.floorMod(window.first, tickMs)
    Box(modifier.clipToBounds().background(MaterialTheme.colorScheme.surfaceContainer)) {
        var tick = firstTick
        while (tick <= window.last) {
            val time = tick
            Text(
                text = LocalizedTimeFormat.format(format, time),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .offset { IntOffset((viewport.xFor(time) - scrollProvider()).roundToInt() + 6, 0) }
                    .align(Alignment.CenterStart),
            )
            tick += tickMs
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelCell(channel: Channel, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .combinedClickable(onClick = onClick)
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (channel.logoUrl != null) {
            AsyncImage(model = channel.logoUrl, contentDescription = channel.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        } else {
            Text(channel.name, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProgramRow(
    channel: Channel,
    programs: List<EpgProgram>,
    viewport: EpgViewport,
    window: LongRange,
    nowMs: Long,
    reminders: Set<Long>,
    scrollProvider: () -> Float,
    onClick: (Channel, EpgProgram) -> Unit,
    onLongClick: (Channel, EpgProgram) -> Unit,
    modifier: Modifier,
) {
    val visible = remember(programs, window) { viewport.visiblePrograms(programs, window) }
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { LocalizedTimeFormat.time(locale) }
    Box(modifier.clipToBounds()) {
        if (visible.isEmpty()) {
            Text(
                stringResource(if (channel.epgChannelId == null) R.string.livetv_epg_no_mapping else R.string.livetv_epg_no_data),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
            )
        }
        for (program in visible) {
            val widthDp: Dp = with(density) { ((program.endMs - program.startMs) * viewport.pxPerMs).toDp() }
            val airing = program.isAiringAt(nowMs)
            val past = program.endMs <= nowMs
            val container = when {
                airing -> MaterialTheme.colorScheme.primaryContainer
                past -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
            Box(
                Modifier
                    .offset { IntOffset((viewport.xFor(program.startMs) - scrollProvider()).roundToInt(), 0) }
                    .width(widthDp)
                    .fillMaxHeight()
                    .padding(1.dp)
                    .background(container, RoundedCornerShape(6.dp))
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                    .combinedClickable(onClick = { onClick(channel, program) }, onLongClick = { onLongClick(channel, program) })
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (program.id in reminders) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = stringResource(R.string.livetv_epg_reminder), modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        if (past && channel.hasCatchup) {
                            Icon(Icons.Filled.History, contentDescription = stringResource(R.string.livetv_epg_catchup), modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(program.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        LocalizedTimeFormat.format(timeFormat, program.startMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun NowLine(viewport: EpgViewport, nowMs: Long, scrollProvider: () -> Float, startPadding: Dp) {
    val color = MaterialTheme.colorScheme.error
    Box(Modifier.fillMaxSize().padding(start = startPadding).clipToBounds()) {
        Box(
            Modifier
                .offset { IntOffset((viewport.xFor(nowMs) - scrollProvider()).roundToInt(), 0) }
                .width(2.dp)
                .fillMaxHeight()
                .background(color),
        )
    }
}
