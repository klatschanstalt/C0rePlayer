package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.SearchResults
import com.c0replayer.desktop.app.AppGraph
import kotlinx.coroutines.delay
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.component.SectionHeader
import com.c0replayer.core.designsystem.glass.GlassCard
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import androidx.compose.foundation.layout.PaddingValues

/** Volltextsuche (FTS5) über Sender, Sendungen, Filme und Serien aller Quellen. */
@Composable
fun SearchScreen(graph: AppGraph, texts: Texts, onResult: (SearchResult) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<SearchResults?>(null) }
    // Bis das aktive Profil feststeht nichts anzeigen, damit gesperrte Inhalte in Kinderprofilen nie kurz aufblitzen.
    val hiddenOrNull by remember { graph.hiddenCategoryIds() }.collectAsState(initial = null as Set<Long>?)
    val filterReady = hiddenOrNull != null
    val hiddenIds = hiddenOrNull ?: emptySet()
    LaunchedEffect(query, hiddenOrNull) {
        if (!filterReady) return@LaunchedEffect
        if (query.isBlank()) {
            results = null
            return@LaunchedEffect
        }
        delay(250)
        results = runCatching {
            val found = graph.search.search(query, graph.clock.nowMs())
            if (hiddenIds.isEmpty()) found else found.withoutHidden(graph, hiddenIds)
        }.getOrNull()
    }
    Column(Modifier.fillMaxSize().padding(C0reTheme.spacing.l)) {
        GlassTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = texts.searchHint,
            leadingIcon = C0reIcons.Search,
            modifier = Modifier.fillMaxWidth(),
        )
        val r = results
        when {
            r == null -> Unit
            r.isEmpty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(title = texts.searchNothing, message = "", icon = C0reIcons.Search)
            }
            else -> LazyColumn(Modifier.fillMaxSize().padding(top = C0reTheme.spacing.m), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                section(texts.channels, r.channels, graph, onResult)
                section(texts.programs, r.programs, graph, onResult)
                section(texts.navMovies, r.movies, graph, onResult)
                section(texts.navSeries, r.series, graph, onResult)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: String,
    entries: List<SearchResult>,
    graph: AppGraph,
    onResult: (SearchResult) -> Unit,
) {
    if (entries.isEmpty()) return
    item { SectionHeader(title = title, modifier = Modifier.padding(top = C0reTheme.spacing.s)) }
    items(entries, key = { "${it.type}-${it.id}" }) { result ->
        GlassCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.s),
            onClick = { onResult(result) },
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(C0reTheme.spacing.s),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
            ) {
                RemoteImage(result.imageUrl, graph.contentResolver, Modifier.size(width = 56.dp, height = 40.dp))
                Column(Modifier.weight(1f)) {
                    Text(result.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = listOfNotNull(result.startMs?.let(::clockTime), result.subtitle).joinToString("  ·  ")
                    if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

/** Kinderprofil: Treffer aus gesperrten Kategorien entfernen (unbekannte Kategorie bleibt sichtbar). */
private suspend fun SearchResults.withoutHidden(graph: AppGraph, hidden: Set<Long>): SearchResults {
    suspend fun categoryOf(r: SearchResult): Long? = when (r.type) {
        SearchResultType.CHANNEL -> graph.live.getChannel(r.id)?.categoryId
        SearchResultType.PROGRAM -> graph.live.program(r.id)?.let { graph.live.channelForEpgId(it.epgChannelId)?.categoryId }
        SearchResultType.MOVIE, SearchResultType.SERIES -> graph.vod.getItem(r.id)?.categoryId
    }
    suspend fun List<SearchResult>.visible() = filter { categoryOf(it) !in hidden }
    return copy(channels = channels.visible(), programs = programs.visible(), movies = movies.visible(), series = series.visible())
}
