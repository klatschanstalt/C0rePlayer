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
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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

    Row(Modifier.fillMaxSize()) {
        // Kategorien
        LazyColumn(Modifier.width(240.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainer)) {
            item { CategoryRow(texts.allChannels, selectedCategory == ALL) { selectedCategory = ALL } }
            item { CategoryRow("★ ${texts.favorites}", selectedCategory == FAVORITES) { selectedCategory = FAVORITES } }
            item { HorizontalDivider(Modifier.padding(vertical = 4.dp)) }
            items(categories, key = { it.id }) { category ->
                CategoryRow(category.displayName, selectedCategory == category.id) { selectedCategory = category.id }
            }
        }
        // Sender
        Column(Modifier.weight(1f).fillMaxHeight()) {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = { Text(texts.filter) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
            )
            if (channels.isEmpty()) {
                EmptyHint(if (allChannels.isEmpty() && selectedCategory == ALL) texts.emptyNoSources else texts.emptyCategory)
            } else {
                val listState = rememberLazyListState()
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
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
        Box(Modifier.width(360.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainer)) {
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
    Text(
        title,
        modifier = Modifier.fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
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
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                LinearProgressIndicator(
                    progress = { ((now - program.startMs).toFloat() / span).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(3.dp),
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

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!channel.logoUrl.isNullOrBlank()) {
            RemoteImage(channel.logoUrl, graph.contentResolver, Modifier.fillMaxWidth().height(120.dp), ContentScale.Fit)
        }
        Text(channel.name, style = MaterialTheme.typography.titleLarge)
        channel.groupTitle?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onPlay) { Text("▶ ${texts.play}") }
            OutlinedButton(onClick = onToggleFavorite) { Text(if (channel.isFavorite) texts.removeFavorite else texts.addFavorite) }
        }
        OutlinedButton(onClick = onMultiView) { Text("▦ ${texts.multiView}") }
        HorizontalDivider()
        if (relevant.isEmpty()) {
            Text(texts.noEpg, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(relevant, key = { it.id }) { program ->
                    val live = program.startMs <= now
                    Column {
                        Text(
                            (if (live) "${texts.nowPlaying} · " else "") + "${clockTime(program.startMs)}–${clockTime(program.endMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (live) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
