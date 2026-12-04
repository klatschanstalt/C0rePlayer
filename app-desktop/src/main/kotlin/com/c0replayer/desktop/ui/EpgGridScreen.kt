package com.c0replayer.desktop.ui

import androidx.compose.ui.unit.IntOffset

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.ScrollState

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.c0replayer.core.model.Reminder
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.desktop.app.AppGraph
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val ALL = -1L
private const val FAVORITES = -2L
private const val SLOT_MS = 30L * 60_000L
private const val BEFORE_MS = 2L * 3_600_000L
private const val AFTER_MS = 24L * 3_600_000L
private val DP_PER_MIN = 4.dp
private val ROW_HEIGHT = 56.dp
private val CHANNEL_WIDTH = 190.dp
private const val PRELOAD_ROWS = 6

private fun msToDp(ms: Long) = DP_PER_MIN * (ms / 60_000f)

/** Live-EPG als 2D-Raster: feste Senderspalte, Zeitleiste, Sendungsblöcke, Jetzt-Linie. Programme werden nur für sichtbare Zeilen geladen. */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun EpgGridScreen(graph: AppGraph, texts: Texts, onPlay: (Channel) -> Unit) {
    // Bis das aktive Profil feststeht nichts anzeigen (Kinderprofil, „Gesperrte Kategorien ausblenden“).
    val hiddenOrNull by remember { graph.hiddenCategoryIds() }.collectAsState(initial = null as Set<Long>?)
    val hiddenIds = hiddenOrNull ?: emptySet()
    val allCategories by remember { graph.live.categories(ContentKind.LIVE) }.collectAsState(emptyList())
    val categories = remember(allCategories, hiddenOrNull) { if (hiddenOrNull == null) emptyList() else allCategories.filter { it.id !in hiddenIds } }
    var selectedCategory by rememberSaveable { mutableStateOf(ALL) }
    val channelsFlow = remember(selectedCategory) {
        when (selectedCategory) {
            ALL -> graph.live.visibleChannels()
            FAVORITES -> graph.live.favorites()
            else -> graph.live.channels(selectedCategory)
        }
    }
    val rawChannels by channelsFlow.collectAsState(emptyList())
    val channels = remember(rawChannels, hiddenOrNull) {
        if (hiddenOrNull == null) emptyList() else if (hiddenIds.isEmpty()) rawChannels else rawChannels.filter { it.categoryId !in hiddenIds }
    }
    LaunchedEffect(hiddenIds, selectedCategory) { if (selectedCategory in hiddenIds) selectedCategory = ALL }

    var nowMs by remember { mutableStateOf(graph.clock.nowMs()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            nowMs = graph.clock.nowMs()
        }
    }
    val windowStart = remember { (graph.clock.nowMs() - BEFORE_MS) / SLOT_MS * SLOT_MS }
    val windowEnd = windowStart + BEFORE_MS + AFTER_MS
    val totalWidth = msToDp(windowEnd - windowStart)

    val hState = rememberScrollState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val loaded = remember(channels) { mutableStateMapOf<String, List<EpgProgram>>() }
    var detail by remember { mutableStateOf<Pair<Channel, EpgProgram>?>(null) }

    // Auf den Beginn des laufenden 30-Minuten-Slots ausrichten, damit die Zeitmarke vollständig sichtbar ist.
    fun nowScrollPx(): Int = with(density) { msToDp((nowMs - windowStart) / SLOT_MS * SLOT_MS).toPx() }.toInt().coerceAtLeast(0)

    LaunchedEffect(Unit) {
        snapshotFlow { hState.maxValue }.first { it > 0 }
        hState.scrollTo(nowScrollPx())
    }

    // Nur Zeilen im (erweiterten) Sichtbereich laden.
    LaunchedEffect(channels) {
        snapshotFlow {
            val v = listState.layoutInfo.visibleItemsInfo
            (v.firstOrNull()?.index ?: 0) to (v.lastOrNull()?.index ?: 0)
        }.collect { (first, last) ->
            if (channels.isEmpty()) return@collect
            val from = (first - PRELOAD_ROWS).coerceAtLeast(0)
            val to = (last + PRELOAD_ROWS).coerceAtMost(channels.lastIndex)
            val ids = channels.subList(from, to + 1).mapNotNull { it.epgChannelId }.filter { it !in loaded }.distinct()
            if (ids.isEmpty()) return@collect
            val result = runCatching { graph.live.programsInWindow(ids, windowStart, windowEnd) }.getOrDefault(emptyMap())
            ids.forEach { loaded[it] = result[it].orEmpty() }
        }
    }

    Column(Modifier.fillMaxSize().padding(C0reTheme.spacing.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                item {
                    GlassChip(selectedCategory == ALL, { selectedCategory = ALL }, texts.allChannels)
                }
                item {
                    GlassChip(selectedCategory == FAVORITES, { selectedCategory = FAVORITES }, texts.favorites)
                }
                items(categories, key = { it.id }) { c ->
                    GlassChip(selectedCategory == c.id, { selectedCategory = c.id }, c.displayName)
                }
            }
            GlassButton(
                onClick = { scope.launch { hState.animateScrollTo(nowScrollPx()) } },
                modifier = Modifier.padding(start = C0reTheme.spacing.s),
                style = GlassButtonStyle.Secondary,
            ) { Text(texts.epgNow) }
        }

        if (channels.isEmpty()) {
            EmptyHint(texts.epgNoChannels)
        } else {
            Column(
                Modifier.fillMaxSize().padding(top = 8.dp)
                    .onPointerEvent(PointerEventType.Scroll, PointerEventPass.Initial) { ev ->
                        if (ev.keyboardModifiers.isShiftPressed) {
                            val ch = ev.changes.firstOrNull() ?: return@onPointerEvent
                            val d = (ch.scrollDelta.y + ch.scrollDelta.x) * 60f
                            hState.dispatchRawDelta(d)
                            ev.changes.forEach { it.consume() }
                        }
                    },
            ) {
                // Zeitleiste
                Row {
                    Box(Modifier.width(CHANNEL_WIDTH))
                    Box(Modifier.weight(1f).horizontalScroll(hState)) {
                        Box(Modifier.width(totalWidth).height(28.dp)) {
                            var t = windowStart
                            while (t < windowEnd) {
                                Text(
                                    clockTime(t),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.offset(x = msToDp(t - windowStart)).padding(start = 4.dp, top = 4.dp),
                                )
                                t += SLOT_MS
                            }
                            NowLine(nowMs, windowStart, 28.dp)
                        }
                    }
                }
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    items(channels, key = { it.id }) { channel ->
                        Row(Modifier.fillMaxWidth().height(ROW_HEIGHT).padding(vertical = 1.dp)) {
                            ChannelCell(graph, channel) { onPlay(channel) }
                            Box(Modifier.weight(1f).horizontalScroll(hState)) {
                                Box(Modifier.width(totalWidth).height(ROW_HEIGHT)) {
                                    val programs = channel.epgChannelId?.let { loaded[it] }.orEmpty()
                                    if (programs.isEmpty() && channel.epgChannelId != null && loaded.containsKey(channel.epgChannelId!!)) {
                                        Text(
                                            texts.epgNoProgram,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.offset(x = nowOffset(nowMs, windowStart)).padding(8.dp),
                                        )
                                    }
                                    programs.forEach { p ->
                                        ProgramBlock(p, nowMs, windowStart, windowEnd, hState) { detail = channel to p }
                                    }
                                    NowLine(nowMs, windowStart, ROW_HEIGHT)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    detail?.let { (channel, p) ->
        val airing = p.isAiringAt(nowMs)
        val upcoming = p.startMs > nowMs
        val remindersOn by remember { graph.preferences.preferences.map { it.remindersEnabled } }.collectAsState(false)
        val hasReminder by remember(p.id) { graph.reminders.programIdsWithReminder().map { p.id in it } }.collectAsState(false)
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(p.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${channel.name} · ${clockTime(p.startMs)} – ${clockTime(p.endMs)}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    p.subtitle?.takeIf { it.isNotBlank() }?.let { Text(it, fontWeight = FontWeight.SemiBold) }
                    Text(p.description?.takeIf { it.isNotBlank() } ?: texts.epgNoDescription)
                    if (!airing) {
                        Text(texts.epgNotAiring, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                if (airing) {
                    GlassButton(onClick = { detail = null; onPlay(channel) }, leadingIcon = C0reIcons.Play) { Text(texts.epgPlay) }
                } else {
                    TextButton(onClick = { detail = null }) { Text(texts.epgClose) }
                }
            },
            dismissButton = when {
                airing -> ({ TextButton(onClick = { detail = null }) { Text(texts.epgClose) } })
                upcoming && remindersOn -> ({
                    TextButton(onClick = {
                        scope.launch {
                            if (hasReminder) {
                                graph.reminders.remove(p.id)
                            } else {
                                graph.reminders.add(Reminder(programId = p.id, channelId = channel.id, title = p.title, channelName = channel.name, startMs = p.startMs))
                            }
                        }
                    }) { Text(if (hasReminder) texts.reminderRemove else texts.reminderSet) }
                })
                else -> null
            },
        )
    }
}

private fun nowOffset(nowMs: Long, windowStart: Long) = msToDp((nowMs - windowStart).coerceAtLeast(0))

@Composable
private fun NowLine(nowMs: Long, windowStart: Long, height: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.offset(x = nowOffset(nowMs, windowStart)).width(2.dp).height(height)
            .background(MaterialTheme.colorScheme.primary),
    )
}

@Composable
private fun ChannelCell(graph: AppGraph, channel: Channel, onClick: () -> Unit) {
    Row(
        Modifier.width(CHANNEL_WIDTH).height(ROW_HEIGHT).padding(end = 4.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            channel.number?.toString().orEmpty(),
            modifier = Modifier.width(28.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        RemoteImage(
            channel.logoUrl, graph.contentResolver, Modifier.size(36.dp),
            contentScale = ContentScale.Fit, placeholder = channel.name.take(2),
        )
        Text(channel.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProgramBlock(p: EpgProgram, nowMs: Long, windowStart: Long, windowEnd: Long, scroll: ScrollState, onClick: () -> Unit) {
    val start = p.startMs.coerceAtLeast(windowStart)
    val end = p.endMs.coerceAtMost(windowEnd)
    if (end <= start) return
    val airing = p.isAiringAt(nowMs)
    val bg = if (airing) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceContainerLow
    val fg = if (airing) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    val density = LocalDensity.current
    val leftPx = with(density) { msToDp(start - windowStart).roundToPx() }
    val widthDp = (msToDp(end - start) - 2.dp).coerceAtLeast(2.dp)
    // Titel „klebt“ am sichtbaren linken Rand, wenn die Sendung vor dem sichtbaren Bereich begonnen hat.
    val maxInsetPx = with(density) { (widthDp - 72.dp).coerceAtLeast(0.dp).roundToPx() }
    Box(
        Modifier.offset(x = msToDp(start - windowStart)).width(widthDp)
            .height(ROW_HEIGHT - 2.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(bg)
            .clickable(onClick = onClick),
    ) {
        Column(
            Modifier.offset { IntOffset((scroll.value - leftPx).coerceIn(0, maxInsetPx), 0) }
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            Text(
                p.title, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium, fontWeight = if (airing) FontWeight.Bold else FontWeight.Normal,
            )
            Text(
                "${clockTime(p.startMs)} – ${clockTime(p.endMs)}", color = fg, maxLines = 1,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
