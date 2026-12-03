package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowState
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.VodItem
import com.c0replayer.desktop.app.AndroidStrings
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DesktopSettings
import com.c0replayer.desktop.app.DesktopSync
import com.c0replayer.desktop.app.Playback
import com.c0replayer.desktop.mpv.RenderMode
import kotlinx.coroutines.launch

enum class Destination { LIVE, MOVIES, SERIES, SEARCH, SOURCES, SETTINGS }

/** Hält den Navigations- und Wiedergabezustand der Desktop-App. */
class AppState(
    val graph: AppGraph,
    val sync: DesktopSync,
    val settings: DesktopSettings,
    val playbackController: PlaybackController,
) {
    val playback = Playback(graph)
    var destination by mutableStateOf(Destination.LIVE)
    var detail by mutableStateOf<VodItem?>(null)
    var playing by mutableStateOf<PlaybackRequest?>(null)
    var renderMode by mutableStateOf(settings.renderMode)
        private set

    fun updateRenderMode(mode: RenderMode) {
        settings.renderMode = mode
        renderMode = mode
    }
}

@Composable
fun AppUi(state: AppState, texts: Texts, dataStrings: AndroidStrings, windowState: WindowState, version: String) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var pendingMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingMessage) {
        pendingMessage?.let {
            snackbar.showSnackbar(it)
            pendingMessage = null
        }
    }

    fun launchPlayback(block: suspend () -> PlaybackRequest?) {
        scope.launch {
            val request = runCatching { block() }.getOrNull()
            if (request == null) pendingMessage = texts.playbackUnavailable else state.playing = request
        }
    }

    val playing = state.playing
    if (playing != null) {
        PlayerScreen(
            request = playing,
            controller = state.playbackController,
            mode = state.renderMode,
            windowState = windowState,
            texts = texts,
            onClose = { state.playing = null },
            onProgress = { pos, dur -> state.graph.scope.launch { state.playback.saveProgress(playing, pos, dur) } },
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize()) {
            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                Text(
                    "C0re",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
                listOf(
                    Destination.LIVE to ("📺" to texts.navLive),
                    Destination.MOVIES to ("🎬" to texts.navMovies),
                    Destination.SERIES to ("🎞" to texts.navSeries),
                    Destination.SEARCH to ("🔍" to texts.navSearch),
                    Destination.SOURCES to ("➕" to texts.navSources),
                    Destination.SETTINGS to ("⚙" to texts.navSettings),
                ).forEach { (destination, iconLabel) ->
                    NavigationRailItem(
                        selected = state.destination == destination,
                        onClick = {
                            state.destination = destination
                            state.detail = null
                        },
                        icon = { Text(iconLabel.first) },
                        label = { Text(iconLabel.second) },
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }
            Box(Modifier.weight(1f).fillMaxSize()) {
                val detail = state.detail
                if (detail != null) {
                    VodDetail(
                        item = detail,
                        graph = state.graph,
                        texts = texts,
                        onBack = { state.detail = null },
                        onPlayMovie = { resume -> launchPlayback { state.playback.forMovie(detail, resume) } },
                        onPlayEpisode = { episode, resume -> launchPlayback { state.playback.forEpisode(detail, episode, resume) } },
                    )
                } else {
                    when (state.destination) {
                        Destination.LIVE -> LiveScreen(state.graph, texts) { channel -> launchPlayback { state.playback.forChannel(channel) } }
                        Destination.MOVIES -> VodScreen(state.graph, texts, ContentKind.MOVIE) { state.detail = it }
                        Destination.SERIES -> VodScreen(state.graph, texts, ContentKind.SERIES) { state.detail = it }
                        Destination.SEARCH -> SearchScreen(state.graph, texts) { result ->
                            scope.launch {
                                when (result.type) {
                                    SearchResultType.CHANNEL -> state.graph.live.getChannel(result.id)?.let { c -> launchPlayback { state.playback.forChannel(c) } }
                                    SearchResultType.PROGRAM -> state.graph.live.program(result.id)
                                        ?.let { state.graph.live.channelForEpgId(it.epgChannelId) }
                                        ?.let { c -> launchPlayback { state.playback.forChannel(c) } }
                                    SearchResultType.MOVIE, SearchResultType.SERIES -> state.detail = state.graph.vod.getItem(result.id)
                                }
                            }
                        }
                        Destination.SOURCES -> SourcesScreen(state.graph, state.sync, texts, dataStrings)
                        Destination.SETTINGS -> SettingsScreen(texts, state.graph.dataDir, state.renderMode, state::updateRenderMode, version)
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}
