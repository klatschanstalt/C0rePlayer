package com.c0replayer.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.component.InfoBadge
import com.c0replayer.core.designsystem.component.LoadingIndicator
import com.c0replayer.core.designsystem.component.PosterCard
import com.c0replayer.core.designsystem.component.ProgressStrip
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassCard
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.desktop.ui.components.rememberResolvedImage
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
        LazyColumn(
            Modifier.width(240.dp).fillMaxHeight().padding(start = C0reTheme.spacing.m, top = C0reTheme.spacing.m, bottom = C0reTheme.spacing.m),
            verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xxs),
        ) {
            item { NavRowText(texts.recentlyAdded, selectedCategory == RECENT) { selectedCategory = RECENT } }
            item { Spacer(Modifier.height(C0reTheme.spacing.xs)) }
            items(categories, key = { it.id }) { c -> NavRowText(c.displayName, selectedCategory == c.id) { selectedCategory = c.id } }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            GlassTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = texts.filter,
                leadingIcon = C0reIcons.Search,
                modifier = Modifier.fillMaxWidth().padding(C0reTheme.spacing.m),
            )
            if (items.isEmpty()) {
                val emptyText = if (all.isEmpty() && selectedCategory == RECENT) texts.emptyNoSources else texts.emptyCategory
                Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    EmptyState(
                        title = emptyText,
                        message = "",
                        icon = if (kind == ContentKind.MOVIE) C0reIcons.Movie else C0reIcons.Series,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(C0reTheme.spacing.m),
                    horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
                    verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.l),
                ) {
                    items(items, key = { it.id }) { item -> VodPoster(item, graph) { onOpen(item) } }
                }
            }
        }
    }
}

@Composable
fun NavRowText(title: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(C0reTheme.radii.s)
    Text(
        title,
        modifier = Modifier.fillMaxWidth()
            .c0reFocusIndication(shape = shape, borderWidth = 2.dp, focusedScale = 1f)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun VodPoster(item: VodItem, graph: AppGraph, onClick: () -> Unit) {
    val image by rememberResolvedImage(item.posterUrl, graph.contentResolver)
    PosterCard(
        title = item.title,
        imageModel = image,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        subtitle = item.year?.toString(),
        width = 150.dp,
    )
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
    Row(Modifier.fillMaxSize().padding(C0reTheme.spacing.xl), horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xl)) {
        Column(Modifier.width(260.dp), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
            GlassButton(onClick = onBack, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Back) { Text(texts.back) }
            RemoteImage(item.posterUrl, graph.contentResolver, Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(MaterialTheme.shapes.medium), placeholder = item.title)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
            Text(item.title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            val meta = listOfNotNull(
                item.year?.toString(),
                item.genre,
                item.rating?.let { "★ %.1f".format(it) },
                item.durationSec?.let { "${it / 60} min" },
            ).joinToString("  ·  ")
            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            item.plot?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 8, overflow = TextOverflow.Ellipsis) }
            if (item.kind == ContentKind.MOVIE) {
                val key = WatchProgress.keyFor(ProgressType.MOVIE, item.id)
                val progress by remember(item.id, profileId) { graph.vod.progressFor(profileId, listOf(key)) }.collectAsState(emptyMap())
                val saved = progress[key]?.takeIf { !it.isCompleted && it.positionMs > 0 }
                Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    if (saved != null) {
                        GlassButton(onClick = { onPlayMovie(true) }, leadingIcon = C0reIcons.Play) {
                            Text("${texts.resume} (${com.c0replayer.desktop.formatTime(saved.positionMs / 1000.0)})")
                        }
                        GlassButton(onClick = { onPlayMovie(false) }, style = GlassButtonStyle.Secondary) { Text(texts.play) }
                    } else {
                        GlassButton(onClick = { onPlayMovie(false) }, leadingIcon = C0reIcons.Play) { Text(texts.play) }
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
                LoadingIndicator(label = texts.episodesLoading)
            }
            false -> Text(texts.episodesFailed, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            true -> Text(texts.emptyCategory, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        seasons.keys.forEach { s ->
            GlassChip(selected = s == currentSeason, onClick = { season = s }, label = "${texts.season} $s")
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
        items(seasons[currentSeason].orEmpty().sortedBy { it.episode }, key = { it.id }) { episode ->
            val saved = progress[WatchProgress.keyFor(ProgressType.EPISODE, episode.id)]
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onPlayEpisode(episode, saved != null && !saved.isCompleted) },
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(C0reTheme.spacing.m),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    InfoBadge("E%02d".format(episode.episode))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
                        Text(episode.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        episode.plot?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (saved != null && saved.positionMs > 0) ProgressStrip(saved.fraction)
                    }
                    downloadSlot(WatchProgress.keyFor(ProgressType.EPISODE, episode.id)) { onDownloadEpisode(episode) }
                }
            }
        }
    }
}
