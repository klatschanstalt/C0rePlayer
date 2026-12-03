package com.c0replayer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.desktop.app.AppGraph
import kotlinx.coroutines.flow.first

private const val RECENT = -1L

/** Filme oder Serien: Kategorien links, Posterraster rechts. Klick öffnet die Detailansicht. */
@Composable
fun VodScreen(graph: AppGraph, texts: Texts, kind: ContentKind, onOpen: (VodItem) -> Unit) {
    // Bis das aktive Profil feststeht nichts anzeigen, damit gesperrte Inhalte in Kinderprofilen nie kurz aufblitzen.
    val hiddenOrNull by remember { graph.hiddenCategoryIds() }.collectAsState(initial = null as Set<Long>?)
    val filterReady = hiddenOrNull != null
    val hiddenIds = hiddenOrNull ?: emptySet()
    val allCategories by remember(kind) { graph.live.categories(kind) }.collectAsState(emptyList())
    val categories = remember(allCategories, hiddenOrNull) { if (!filterReady) emptyList() else allCategories.filter { it.id !in hiddenIds } }
    var selectedCategory by rememberSaveable(kind) { mutableStateOf(RECENT) }
    var filter by rememberSaveable(kind) { mutableStateOf("") }
    val itemsFlow = remember(kind, selectedCategory) {
        if (selectedCategory == RECENT) graph.vod.recentlyAdded(kind, 300) else graph.vod.byCategory(selectedCategory)
    }
    val rawItems by itemsFlow.collectAsState(emptyList())
    val all = remember(rawItems, hiddenOrNull) {
        if (!filterReady) emptyList() else if (hiddenIds.isEmpty()) rawItems else rawItems.filter { it.categoryId !in hiddenIds }
    }
    LaunchedEffect(hiddenIds, selectedCategory) {
        if (selectedCategory in hiddenIds) selectedCategory = RECENT
    }
    val items = remember(all, filter) { if (filter.isBlank()) all else all.filter { it.title.contains(filter.trim(), true) } }

    Row(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.width(240.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainer)) {
            item { NavRowText(texts.recentlyAdded, selectedCategory == RECENT) { selectedCategory = RECENT } }
            item { HorizontalDivider(Modifier.padding(vertical = 4.dp)) }
            items(categories, key = { it.id }) { c -> NavRowText(c.displayName, selectedCategory == c.id) { selectedCategory = c.id } }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = { Text(texts.filter) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
            )
            if (items.isEmpty()) {
                EmptyHint(if (all.isEmpty() && selectedCategory == RECENT) texts.emptyNoSources else texts.emptyCategory)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(items, key = { it.id }) { item -> PosterCard(item, graph) { onOpen(item) } }
                }
            }
        }
    }
}

@Composable
fun NavRowText(title: String, selected: Boolean, onClick: () -> Unit) {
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
private fun PosterCard(item: VodItem, graph: AppGraph, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        RemoteImage(item.posterUrl, graph.contentResolver, Modifier.fillMaxWidth().aspectRatio(2f / 3f), placeholder = item.title)
        Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        item.year?.let { Text(it.toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Detailansicht für Film oder Serie (Serie: Staffeln/Episoden werden bei Bedarf von der Quelle geladen). */
@Composable
fun VodDetail(
    item: VodItem,
    graph: AppGraph,
    texts: Texts,
    onBack: () -> Unit,
    onPlayMovie: (resume: Boolean) -> Unit,
    onPlayEpisode: (Episode, resume: Boolean) -> Unit,
    downloadSlot: @Composable (contentKey: String, onStart: () -> Unit) -> Unit = { _, _ -> },
    onDownloadMovie: () -> Unit = {},
    onDownloadEpisode: (Episode) -> Unit = {},
) {
    val profileId by graph.preferences.activeProfileId.collectAsState(1L)
    Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.width(260.dp)) {
            TextButton(onClick = onBack) { Text("← ${texts.back}") }
            RemoteImage(item.posterUrl, graph.contentResolver, Modifier.fillMaxWidth().aspectRatio(2f / 3f), placeholder = item.title)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(item.title, style = MaterialTheme.typography.headlineMedium)
            val meta = listOfNotNull(
                item.year?.toString(),
                item.genre,
                item.rating?.let { "★ %.1f".format(it) },
                item.durationSec?.let { "${it / 60} min" },
            ).joinToString("  ·  ")
            if (meta.isNotEmpty()) Text(meta, color = MaterialTheme.colorScheme.onSurfaceVariant)
            item.plot?.let { Text(it, maxLines = 8, overflow = TextOverflow.Ellipsis) }
            if (item.kind == ContentKind.MOVIE) {
                val key = WatchProgress.keyFor(ProgressType.MOVIE, item.id)
                val progress by remember(item.id, profileId) { graph.vod.progressFor(profileId, listOf(key)) }.collectAsState(emptyMap())
                val saved = progress[key]?.takeIf { !it.isCompleted && it.positionMs > 0 }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (saved != null) {
                        Button(onClick = { onPlayMovie(true) }) { Text("▶ ${texts.resume} (${com.c0replayer.desktop.formatTime(saved.positionMs / 1000.0)})") }
                        OutlinedButton(onClick = { onPlayMovie(false) }) { Text(texts.play) }
                    } else {
                        Button(onClick = { onPlayMovie(false) }) { Text("▶ ${texts.play}") }
                    }
                    downloadSlot(key, onDownloadMovie)
                }
            } else {
                SeriesEpisodes(item, graph, texts, profileId, onPlayEpisode, downloadSlot, onDownloadEpisode)
            }
        }
    }
}

@Composable
private fun SeriesEpisodes(
    series: VodItem,
    graph: AppGraph,
    texts: Texts,
    profileId: Long,
    onPlayEpisode: (Episode, Boolean) -> Unit,
    downloadSlot: @Composable (contentKey: String, onStart: () -> Unit) -> Unit,
    onDownloadEpisode: (Episode) -> Unit,
) {
    var loadState by remember(series.id) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(series.id) {
        loadState = runCatching { graph.contentResolver.loadEpisodes(series.id) }.getOrDefault(false)
    }
    val episodes by remember(series.id) { graph.vod.episodes(series.id) }.collectAsState(emptyList())
    val seasons = remember(episodes) { episodes.groupBy { it.season }.toSortedMap() }
    var season by remember(series.id) { mutableStateOf<Int?>(null) }
    val currentSeason = season ?: seasons.keys.firstOrNull()
    val keys = remember(episodes) { episodes.map { WatchProgress.keyFor(ProgressType.EPISODE, it.id) } }
    val progress by remember(keys, profileId) { graph.vod.progressFor(profileId, keys) }.collectAsState(emptyMap())

    if (episodes.isEmpty()) {
        when (loadState) {
            null -> {
                Text(texts.episodesLoading)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            false -> Text(texts.episodesFailed, color = MaterialTheme.colorScheme.error)
            true -> Text(texts.emptyCategory, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        seasons.keys.forEach { s ->
            FilterChip(selected = s == currentSeason, onClick = { season = s }, label = { Text("${texts.season} $s") })
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(seasons[currentSeason].orEmpty().sortedBy { it.episode }, key = { it.id }) { episode ->
            val saved = progress[WatchProgress.keyFor(ProgressType.EPISODE, episode.id)]
            Row(
                Modifier.fillMaxWidth().clickable { onPlayEpisode(episode, saved != null && !saved.isCompleted) }
                    .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("E%02d".format(episode.episode), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Column(Modifier.weight(1f)) {
                    Text(episode.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    episode.plot?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (saved != null && saved.positionMs > 0) {
                        LinearProgressIndicator(progress = { saved.fraction }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                    }
                }
                downloadSlot(WatchProgress.keyFor(ProgressType.EPISODE, episode.id)) { onDownloadEpisode(episode) }
            }
        }
    }
}
