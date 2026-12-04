package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.WindowState
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.VodItem
import com.c0replayer.desktop.app.AndroidStrings
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DesktopSettings
import com.c0replayer.desktop.external.ExternalPlayerLauncher
import com.c0replayer.desktop.app.DesktopSync
import com.c0replayer.desktop.app.Playback
import com.c0replayer.desktop.app.DesktopCast
import com.c0replayer.desktop.app.DownloadManager
import com.c0replayer.desktop.app.LiveRecorder
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.core.model.ProgressType
import com.c0replayer.desktop.mpv.RenderMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import com.c0replayer.core.designsystem.component.GlassNavItem
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.desktop.app.DesktopUpdater
import com.c0replayer.desktop.ui.shell.DesktopShell

enum class Destination { LIVE, GUIDE, MOVIES, SERIES, SEARCH, DOWNLOADS, SOURCES, SETTINGS }

/** Hält den Navigations- und Wiedergabezustand der Desktop-App. */
class AppState(
    val graph: AppGraph,
    val sync: DesktopSync,
    val settings: DesktopSettings,
    val playbackController: PlaybackController,
) {
    val playback = Playback(graph)
    val externalPlayers = ExternalPlayerLauncher(settings)
    var destination by mutableStateOf(Destination.LIVE)
    var detail by mutableStateOf<VodItem?>(null)
    var playing by mutableStateOf<PlaybackRequest?>(null)
    var renderMode by mutableStateOf(settings.renderMode)
        private set
    val downloads = DownloadManager(graph)
    val recorder = LiveRecorder(graph)
    val cast by lazy { DesktopCast() }

    /** Miniplayer (Bild-im-Bild): eigenes, immer sichtbares Fenster. */
    var miniPlayer by mutableStateOf<PlaybackRequest?>(null)

    /** Multi-View mit den Startsendern; `null` = aus. */
    var multiView by mutableStateOf<List<Channel>?>(null)

    /** Sender der aktuellen Live-Wiedergabe (für Aufnahme-Dateinamen). */
    var playingChannel by mutableStateOf<Channel?>(null)

    fun closePlayer() {
        recorder.stop(playbackController.player)
        playing = null
        playingChannel = null
    }

    /** Lokale Datei bevorzugen (Download), sonst Quelle. */
    fun withLocalFile(request: PlaybackRequest?): PlaybackRequest? {
        val key = request?.progress?.contentKey ?: return request
        val file = downloads.localFileFor(key) ?: return request
        return request.copy(url = file.absolutePath, userAgent = null, referrer = null)
    }

    fun updateRenderMode(mode: RenderMode) {
        settings.renderMode = mode
        renderMode = mode
    }
}

@Composable
fun AppUi(state: AppState, texts: Texts, dataStrings: AndroidStrings, windowState: WindowState, version: String, onExit: () -> Unit = {}) {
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

    // Fenster minimiert: Auto-PiP (Miniplayer) bzw. Pause, wenn Hintergrundwiedergabe aus ist.
    LaunchedEffect(windowState) {
        snapshotFlow { windowState.isMinimized }.collect { minimized ->
            val current = state.playing
            if (!minimized || current == null) return@collect
            val settings = state.graph.preferences.playerSettings.first()
            val player = state.playbackController.player
            if (settings.autoEnterPip) {
                // getProperty wartet auf den mpv-Befehls-Thread: nie im UI-Thread aufrufen.
                val posMs = ((withContext(Dispatchers.IO) { player?.getProperty("time-pos")?.toDoubleOrNull() } ?: 0.0) * 1000).toLong()
                state.miniPlayer = current.copy(startPositionMs = if (current.isLive) 0 else posMs)
                state.closePlayer()
            } else if (!settings.backgroundPlayback) {
                player?.setProperty("pause", "yes")
            }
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
            onClose = { state.closePlayer() },
            externalPlayers = state.externalPlayers,
            onProgress = { pos, dur -> state.graph.scope.launch { state.playback.saveProgress(playing, pos, dur) } },
            onScrobble = { action, percent ->
                val target = playing.progress
                if (target != null) {
                    state.graph.scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching {
                            state.graph.traktScrobbler.onPlaybackEvent(
                                com.c0replayer.core.model.PlaybackEvent(target.type, target.itemId, action, percent),
                            )
                        }
                    }
                }
            },
            extraControls = { player ->
                val channel = state.playingChannel
                if (playing.isLive && channel != null) RecordButton(state.recorder, player, channel.name, texts)
                CastButton(state.cast, playing, texts) { player.setProperty("pause", "yes") }
            },
            onMiniPlayer = { pos ->
                state.miniPlayer = playing.copy(startPositionMs = if (playing.isLive) 0 else pos)
                state.closePlayer()
            },
        )
        return
    }
    val multi = state.multiView
    if (multi != null) {
        MultiViewScreen(state.graph, state.playbackController.lib, texts, multi) { state.multiView = null }
        return
    }

    val updater = remember { DesktopUpdater(state.graph, version).also { it.onExitRequested = onExit } }
    LaunchedEffect(Unit) { updater.autoCheckIfDue() }
    LaunchedEffect(Unit) { com.c0replayer.desktop.mpv.MpvUserDefaults.updateDesktop(state.settings.playbackOptions) }
    LaunchedEffect(Unit) { state.graph.preferences.playerSettings.collect { com.c0replayer.desktop.mpv.MpvUserDefaults.update(it) } }
    val navEntries = listOf(
        Destination.LIVE to GlassNavItem(texts.navLive, C0reIcons.LiveTv),
        Destination.GUIDE to GlassNavItem(texts.navGuide, C0reIcons.Epg),
        Destination.MOVIES to GlassNavItem(texts.navMovies, C0reIcons.Movie),
        Destination.SERIES to GlassNavItem(texts.navSeries, C0reIcons.Series),
        Destination.SEARCH to GlassNavItem(texts.navSearch, C0reIcons.Search),
        Destination.DOWNLOADS to GlassNavItem(texts.navDownloads, C0reIcons.Download),
        Destination.SOURCES to GlassNavItem(texts.navSources, C0reIcons.Add),
        Destination.SETTINGS to GlassNavItem(texts.navSettings, C0reIcons.Settings),
    )

    Box(Modifier.fillMaxSize()) {
        DesktopShell(
            items = navEntries.map { it.second },
            selected = navEntries.indexOfFirst { it.first == state.destination }.coerceAtLeast(0),
            onSelect = { index ->
                state.destination = navEntries[index].first
                state.detail = null
            },
            banner = {
                UpdateBanner(updater, texts) {
                    state.destination = Destination.SETTINGS
                    state.detail = null
                }
            },
        ) {
            Box(Modifier.fillMaxSize()) {
                val detail = state.detail
                if (detail != null) {
                    VodDetail(
                        item = detail,
                        graph = state.graph,
                        texts = texts,
                        onBack = { state.detail = null },
                        onPlayMovie = { resume -> launchPlayback { state.withLocalFile(state.playback.forMovie(detail, resume)) } },
                        onPlayEpisode = { episode, resume -> launchPlayback { state.withLocalFile(state.playback.forEpisode(detail, episode, resume)) } },
                        downloadSlot = { key, onStart -> DownloadButton(state.downloads, key, texts, onStart) },
                        onDownloadMovie = {
                            scope.launch {
                                val request = state.playback.forMovie(detail, resume = false)
                                if (request == null || state.downloads.start(request, detail.sourceId, texts.navMovies) == null) pendingMessage = texts.playbackUnavailable
                            }
                        },
                        onDownloadEpisode = { episode ->
                            scope.launch {
                                val request = state.playback.forEpisode(detail, episode, resume = false)
                                if (request == null || state.downloads.start(request, episode.sourceId, texts.navSeries) == null) pendingMessage = texts.playbackUnavailable
                            }
                        },
                    )
                } else {
                    when (state.destination) {
                        Destination.LIVE -> LiveScreen(
                            state.graph, texts,
                            onPlay = { channel -> state.playingChannel = channel; launchPlayback { state.playback.forChannel(channel) } },
                            onMultiView = { channel -> state.multiView = listOf(channel) },
                        )
                        Destination.GUIDE -> EpgGridScreen(state.graph, texts) { channel ->
                            state.playingChannel = channel
                            launchPlayback { state.playback.forChannel(channel) }
                        }
                        Destination.DOWNLOADS -> DownloadsScreen(state.graph, state.downloads, state.recorder, texts) { title, file ->
                            state.playing = PlaybackRequest(url = file.absolutePath, title = title, isLive = false)
                        }
                        Destination.MOVIES -> VodScreen(state.graph, texts, ContentKind.MOVIE) { state.detail = it }
                        Destination.SERIES -> VodScreen(state.graph, texts, ContentKind.SERIES) { state.detail = it }
                        Destination.SEARCH -> SearchScreen(state.graph, texts) { result ->
                            scope.launch {
                                when (result.type) {
                                    SearchResultType.CHANNEL -> state.graph.live.getChannel(result.id)?.let { c -> state.playingChannel = c; launchPlayback { state.playback.forChannel(c) } }
                                    SearchResultType.PROGRAM -> state.graph.live.program(result.id)
                                        ?.let { state.graph.live.channelForEpgId(it.epgChannelId) }
                                        ?.let { c -> state.playingChannel = c; launchPlayback { state.playback.forChannel(c) } }
                                    SearchResultType.MOVIE, SearchResultType.SERIES -> state.detail = state.graph.vod.getItem(result.id)
                                }
                            }
                        }
                        Destination.SOURCES -> SourcesScreen(state.graph, state.sync, texts, dataStrings)
                        Destination.SETTINGS -> SettingsScreen(state.graph, texts, state.graph.dataDir, state.renderMode, state::updateRenderMode, version, updater, externalPlayers = state.externalPlayers, desktopSettings = state.settings, lib = state.playbackController.lib.getOrNull()) {
                            state.destination = Destination.SOURCES
                            state.detail = null
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}
