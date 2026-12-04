package com.c0replayer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.clip
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassListDivider
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.component.LiveBadge
import com.c0replayer.core.designsystem.component.ProgressStrip
import com.c0replayer.core.designsystem.glass.GlassCard
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.desktop.app.AppGraph
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private const val ALL = -1L
private const val FAVORITES = -2L

/** Live-TV: Kategorien · Senderliste mit „Läuft gerade“ · Details mit Programmvorschau. Doppelklick spielt ab. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LiveScreen(graph: AppGraph, texts: Texts, onPlay: (Channel) -> Unit, onMultiView: (Channel) -> Unit = {}) {
    // Bis das aktive Profil feststeht nichts anzeigen, damit gesperrte Inhalte in Kinderprofilen nie kurz aufblitzen.
    val hiddenOrNull by remember { graph.hiddenCategoryIds() }.collectAsState(initial = null as Set<Long>?)
    val filterReady = hiddenOrNull != null
    val hiddenIds = hiddenOrNull ?: emptySet()
    val allCategories by remember { graph.live.categories(ContentKind.LIVE) }.collectAsState(emptyList())
    val categories = remember(allCategories, hiddenOrNull) { if (!filterReady) emptyList() else allCategories.filter { it.id !in hiddenIds } }
    var selectedCategory by rememberSaveable { mutableStateOf(ALL) }
    var filter by rememberSaveable { mutableStateOf("") }
    val channelsFlow = remember(selectedCategory) {
        when (selectedCategory) {
            ALL -> graph.live.visibleChannels()
            FAVORITES -> graph.live.favorites()
            else -> graph.live.channels(selectedCategory)
        }
    }
    val rawChannels by channelsFlow.collectAsState(emptyList())
    val allChannels = remember(rawChannels, hiddenOrNull) {
        if (!filterReady) emptyList() else if (hiddenIds.isEmpty()) rawChannels else rawChannels.filter { it.categoryId !in hiddenIds }
    }
    LaunchedEffect(hiddenIds, selectedCategory) {
        if (selectedCategory in hiddenIds) selectedCategory = ALL
    }
    val channels = remember(allChannels, filter) {
        if (filter.isBlank()) allChannels else allChannels.filter { it.name.contains(filter.trim(), ignoreCase = true) }
    }
    var selected by remember { mutableStateOf<Channel?>(null) }
    LaunchedEffect(channels) {
        if (selected == null || channels.none { it.id == selected?.id }) selected = channels.firstOrNull()
    }
    val scope = rememberCoroutineScope()

    val now = remember(channels) { graph.clock.nowMs() }
    val nowPlaying by produceState(emptyMap<String, EpgProgram>(), channels) {
        val ids = channels.mapNotNull { it.epgChannelId }.distinct()
        value = if (ids.isEmpty()) emptyMap() else runCatching { graph.live.nowPlaying(ids, now) }.getOrDefault(emptyMap())
    }

    Row(
        Modifier.fillMaxSize().padding(C0reTheme.spacing.m),
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        // Kategorien
        GlassCard(Modifier.width(240.dp).fillMaxHeight(), contentPadding = PaddingValues(C0reTheme.spacing.s)) {
            LazyColumn(Modifier.fillMaxSize()) {
                item { CategoryRow(texts.allChannels, selectedCategory == ALL) { selectedCategory = ALL } }
                item { CategoryRow("★ ${texts.favorites}", selectedCategory == FAVORITES) { selectedCategory = FAVORITES } }
                item { GlassListDivider(Modifier.padding(vertical = C0reTheme.spacing.xs)) }
                items(categories, key = { it.id }) { category ->
                    CategoryRow(category.displayName, selectedCategory == category.id) { selectedCategory = category.id }
                }
            }
        }
        // Sender
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            GlassTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = texts.filter,
                leadingIcon = C0reIcons.Search,
                modifier = Modifier.fillMaxWidth(),
            )
            if (channels.isEmpty()) {
                EmptyHint(if (allChannels.isEmpty() && selectedCategory == ALL) texts.emptyNoSources else texts.emptyCategory)
            } else {
                val listState = rememberLazyListState()
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
                    items(channels, key = { it.id }) { channel ->
                        val program = channel.epgChannelId?.let { nowPlaying[it] }
                        ChannelRow(
                            channel = channel,
                            program = program,
                            now = now,
                            selected = selected?.id == channel.id,
                            graph = graph,
                            modifier = Modifier
                                .clickable { selected = channel }
                                .onPointerEvent(PointerEventType.Press) { event ->
                                    if (event.buttons.isPrimaryPressed && (event.nativeEvent as? java.awt.event.MouseEvent)?.clickCount == 2) {
                                        onPlay(channel)
                                    }
                                },
                        )
                    }
                }
            }
        }
        // Details
        val current = selected
        GlassCard(Modifier.width(360.dp).fillMaxHeight(), contentPadding = PaddingValues(0.dp)) {
            if (current != null) {
                ChannelDetail(
                    channel = allChannels.firstOrNull { it.id == current.id } ?: current,
                    graph = graph,
                    texts = texts,
                    onPlay = { onPlay(current) },
                    onMultiView = { onMultiView(current) },
                    onToggleFavorite = { scope.launch { graph.live.toggleFavorite(current.id) } },
                )
            }
        }
    }
}

@Composable
private fun CategoryRow(title: String, selected: Boolean, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Text(
        title,
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = C0reTheme.spacing.m, vertical = C0reTheme.spacing.s + C0reTheme.spacing.xs),
        style = MaterialTheme.typography.bodyMedium,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ChannelRow(
    channel: Channel,
    program: EpgProgram?,
    now: Long,
    selected: Boolean,
    graph: AppGraph,
    modifier: Modifier,
) {
    Row(
        modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = C0reTheme.spacing.m, vertical = C0reTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        Text(channel.number?.toString() ?: "", modifier = Modifier.width(40.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        RemoteImage(
            channel.logoUrl, graph.contentResolver, Modifier.size(width = 64.dp, height = 40.dp), ContentScale.Fit,
            placeholder = channel.name.take(2).uppercase().takeIf { channel.logoUrl.isNullOrBlank() },
        )
        Column(Modifier.weight(1f)) {
            Text(
                (if (channel.isFavorite) "★ " else "") + channel.name,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (program != null) {
                Text(
                    "${clockTime(program.startMs)}  ${program.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val span = (program.endMs - program.startMs).coerceAtLeast(1)
                ProgressStrip(
                    progress = ((now - program.startMs).toFloat() / span).coerceIn(0f, 1f),
                    modifier = Modifier.padding(top = C0reTheme.spacing.xs),
                )
            }
        }
    }
}

@Composable
private fun ChannelDetail(
    channel: Channel,
    graph: AppGraph,
    texts: Texts,
    onPlay: () -> Unit,
    onMultiView: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val now = remember(channel.id) { graph.clock.nowMs() }
    val upcoming by remember(channel.id) {
        channel.epgChannelId?.let { graph.live.upcoming(it, now - 4 * 3_600_000L, 30) } ?: flowOf(emptyList())
    }.collectAsState(emptyList())
    val relevant = upcoming.filter { it.endMs > now }

    Column(Modifier.fillMaxSize().padding(C0reTheme.spacing.l), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
        if (!channel.logoUrl.isNullOrBlank()) {
            RemoteImage(channel.logoUrl, graph.contentResolver, Modifier.fillMaxWidth().height(120.dp), ContentScale.Fit)
        }
        Text(channel.name, style = MaterialTheme.typography.titleLarge)
        channel.groupTitle?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassButton(onClick = onPlay, leadingIcon = C0reIcons.Play) { Text(texts.play) }
            GlassButton(onClick = onToggleFavorite, style = GlassButtonStyle.Secondary) {
                Text(if (channel.isFavorite) texts.removeFavorite else texts.addFavorite)
            }
        }
        GlassButton(onClick = onMultiView, style = GlassButtonStyle.Secondary) { Text("▦ ${texts.multiView}") }
        GlassListDivider(Modifier.padding(horizontal = 0.dp))
        if (relevant.isEmpty()) {
            Text(texts.noEpg, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                items(relevant, key = { it.id }) { program ->
                    val live = program.startMs <= now
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                            if (live) LiveBadge(text = texts.nowPlaying, pulsing = false)
                            Text(
                                "${clockTime(program.startMs)}–${clockTime(program.endMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (live) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(program.title, fontWeight = if (live) FontWeight.SemiBold else FontWeight.Normal)
                        if (live) {
                            program.description?.let {
                                Spacer(Modifier.height(4.dp))
                                Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 6, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
