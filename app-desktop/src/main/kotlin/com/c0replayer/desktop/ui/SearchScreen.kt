package com.c0replayer.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.SearchResults
import com.c0replayer.desktop.app.AppGraph
import kotlinx.coroutines.delay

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
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(texts.searchHint) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val r = results
        when {
            r == null -> Unit
            r.isEmpty -> EmptyHint(texts.searchNothing)
            else -> LazyColumn(Modifier.fillMaxSize().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
    item { Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) }
    items(entries, key = { "${it.type}-${it.id}" }) { result ->
        Row(
            Modifier.fillMaxWidth().clickable { onResult(result) }.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RemoteImage(result.imageUrl, graph.contentResolver, Modifier.size(width = 56.dp, height = 40.dp))
            Column(Modifier.weight(1f)) {
                Text(result.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(result.startMs?.let(::clockTime), result.subtitle).joinToString("  ·  ")
                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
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
