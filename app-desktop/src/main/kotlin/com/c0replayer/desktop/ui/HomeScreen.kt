package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.PosterCard
import com.c0replayer.core.designsystem.glass.GlassCard
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ChannelProgram
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.ui.components.rememberResolvedImage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Reine Filter der Startseite (JVM-testbar): blendet Inhalte unsichtbarer Kategorien aus (Kinderprofil, gesperrte Kategorien). */
object HomeFilter {
    fun channels(items: List<Channel>, hidden: Set<Long>): List<Channel> =
        if (hidden.isEmpty()) items else items.filter { it.categoryId !in hidden }

    fun events(items: List<ChannelProgram>, hidden: Set<Long>): List<ChannelProgram> =
        if (hidden.isEmpty()) items else items.filter { it.channel.categoryId !in hidden }

    fun vod(items: List<VodItem>, hidden: Set<Long>): List<VodItem> =
        if (hidden.isEmpty()) items else items.filter { it.categoryId !in hidden }

    /** „Weiterschauen“: nur nicht abgeschlossene Film-/Episoden-Einträge (Live und Catch-up zählen nicht). */
    fun resumable(items: List<WatchProgress>): List<WatchProgress> =
        items.filter { !it.isCompleted && it.type != com.c0replayer.core.model.ProgressType.LIVE }
}

private const val EVENT_HORIZON_MS = 6 * 3_600_000L

/**
 * Startseite wie `feature:home` auf Android: Weiterschauen, Live-Events aus dem EPG, Favoriten-Schnellstart und
 * neu hinzugefügte Filme/Serien. Alle Daten stammen aus den gemeinsamen Repositories.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun HomeScreen(
    graph: AppGraph,
    texts: Texts,
    onPlayChannel: (Channel) -> Unit,
    onResume: (WatchProgress) -> Unit,
    onOpenVod: (VodItem) -> Unit,
    onAddSource: () -> Unit,
) {
    // Bis das aktive Profil feststeht nichts anzeigen, damit gesperrte Inhalte nie kurz aufblitzen.
    val hiddenOrNull by remember { graph.hiddenCategoryIds() }.collectAsState(initial = null as Set<Long>?)
    val hidden = hiddenOrNull
    val sources by remember { graph.sources.sources() }.collectAsState(null as List<com.c0replayer.core.model.SourceConfig>?)
    val progress by remember { graph.preferences.activeProfileId.flatMapLatest { graph.vod.continueWatching(it, 20) }.map { HomeFilter.resumable(it) } }
        .collectAsState(emptyList())
    val now = remember { graph.clock.nowMs() }
    val events by remember { graph.live.sportEvents(now, EVENT_HORIZON_MS, 20) }.collectAsState(emptyList())
    val favorites by remember { graph.live.favorites() }.collectAsState(emptyList())
    val movies by remember { graph.vod.recentlyAdded(ContentKind.MOVIE, 20) }.collectAsState(emptyList())
    val series by remember { graph.vod.recentlyAdded(ContentKind.SERIES, 20) }.collectAsState(emptyList())
    if (hidden == null || sources == null) return
    if (sources!!.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(C0reTheme.spacing.xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            EmptyState(title = texts.homeWelcome, message = texts.emptyNoSources, icon = C0reIcons.Add)
            GlassButton(onClick = onAddSource, leadingIcon = C0reIcons.Add) { Text(texts.addSource) }
        }
        return
    }
    val shownEvents = remember(events, hidden) { HomeFilter.events(events, hidden) }
    val shownFavorites = remember(favorites, hidden) { HomeFilter.channels(favorites, hidden).take(20) }
    val shownMovies = remember(movies, hidden) { HomeFilter.vod(movies, hidden) }
    val shownSeries = remember(series, hidden) { HomeFilter.vod(series, hidden) }
    val nowPlaying by produceState(emptyMap<String, EpgProgram>(), shownFavorites) {
        val ids = shownFavorites.mapNotNull { it.epgChannelId }.distinct()
        value = if (ids.isEmpty()) emptyMap() else runCatching { graph.live.nowPlaying(ids, graph.clock.nowMs()) }.getOrDefault(emptyMap())
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(C0reTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.l),
    ) {
        item { Text(texts.navHome, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface) }
        if (progress.isNotEmpty()) item {
            HomeRow(texts.homeContinue) {
                items(progress, key = { it.contentKey }) { p ->
                    val image by rememberResolvedImage(p.posterUrl, graph.contentResolver)
                    PosterCard(
                        title = p.title, imageModel = image, onClick = { onResume(p) },
                        progress = p.fraction, width = 150.dp,
                    )
                }
            }
        }
        if (shownEvents.isNotEmpty()) item {
            HomeRow(texts.homeLiveEvents) {
                items(shownEvents, key = { it.channel.id to it.program.id }) { e ->
                    GlassCard(
                        Modifier.width(260.dp), onClick = { onPlayChannel(e.channel) },
                        shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(C0reTheme.spacing.m),
                    ) {
                        Text(e.program.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${e.channel.name} · ${clockTime(e.program.startMs)} – ${clockTime(e.program.endMs)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (e.program.isAiringAt(now)) {
                            Text(texts.nowPlaying, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
        if (shownFavorites.isNotEmpty()) item {
            HomeRow(texts.homeFavorites) {
                items(shownFavorites, key = { it.id }) { c ->
                    GlassCard(
                        Modifier.width(240.dp), onClick = { onPlayChannel(c) },
                        shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(C0reTheme.spacing.s),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                            RemoteImage(c.logoUrl, graph.contentResolver, Modifier.size(44.dp), ContentScale.Fit, placeholder = c.name.take(2))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                c.epgChannelId?.let { nowPlaying[it] }?.let {
                                    Text(it.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (shownMovies.isNotEmpty()) item { HomeVodRow(texts.homeNewMovies, shownMovies, graph, onOpenVod) }
        if (shownSeries.isNotEmpty()) item { HomeVodRow(texts.homeNewSeries, shownSeries, graph, onOpenVod) }
    }
}

@Composable
private fun HomeRow(title: String, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s), content = content)
    }
}

@Composable
private fun HomeVodRow(title: String, items: List<VodItem>, graph: AppGraph, onOpen: (VodItem) -> Unit) {
    HomeRow(title) {
        items(items, key = { it.id }) { item ->
            val image by rememberResolvedImage(item.posterUrl, graph.contentResolver)
            PosterCard(title = item.title, imageModel = image, onClick = { onOpen(item) }, subtitle = item.year?.toString(), width = 150.dp)
        }
    }
}
