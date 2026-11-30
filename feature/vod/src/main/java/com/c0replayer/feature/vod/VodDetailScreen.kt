package com.c0replayer.feature.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.OfflineDownload
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress

@Composable
fun VodDetailRoute(vodId: Long, onBack: () -> Unit, onPlayMovie: (vodId: Long) -> Unit, onPlayEpisode: (episodeId: Long) -> Unit) {
    val viewModel: VodDetailViewModel = hiltViewModel()
    LaunchedEffect(vodId) { viewModel.load(vodId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    VodDetailScreen(
        state = state,
        onBack = onBack,
        onPlayMovie = onPlayMovie,
        onPlayEpisode = onPlayEpisode,
        onDownloadMovie = viewModel::downloadMovie,
        onDownloadEpisode = viewModel::downloadEpisode,
        onSelectSeason = viewModel::selectSeason,
        onRetryEpisodes = viewModel::retryEpisodes,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VodDetailScreen(
    state: VodDetailUiState,
    onBack: () -> Unit,
    onPlayMovie: (Long) -> Unit,
    onPlayEpisode: (Long) -> Unit,
    onDownloadMovie: () -> Unit,
    onDownloadEpisode: (Episode) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRetryEpisodes: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.vod_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        val item = state.item
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            item == null -> EmptyState(
                icon = Icons.Filled.Movie,
                title = stringResource(R.string.vod_detail_not_found_title),
                message = stringResource(R.string.vod_detail_not_found_message),
                modifier = Modifier.padding(padding),
            )
            else -> DetailContent(
                state = state,
                item = item,
                onPlayMovie = onPlayMovie,
                onPlayEpisode = onPlayEpisode,
                onDownloadMovie = onDownloadMovie,
                onDownloadEpisode = onDownloadEpisode,
                onSelectSeason = onSelectSeason,
                onRetryEpisodes = onRetryEpisodes,
                bottomPadding = padding.calculateBottomPadding(),
            )
        }
    }
}

@Composable
private fun DetailContent(
    state: VodDetailUiState,
    item: VodItem,
    onPlayMovie: (Long) -> Unit,
    onPlayEpisode: (Long) -> Unit,
    onDownloadMovie: () -> Unit,
    onDownloadEpisode: (Episode) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRetryEpisodes: () -> Unit,
    bottomPadding: Dp,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
    ) {
        item(key = "header") { DetailHeader(item) }
        item(key = "meta") { MetaSection(item) }
        item(key = "actions") {
            if (state.isSeries) {
                SeriesActions(state, onPlayEpisode)
            } else {
                MovieActions(state, item, onPlayMovie, onDownloadMovie)
            }
        }
        item.plot?.takeIf { it.isNotBlank() }?.let { plot ->
            item(key = "plot") {
                Text(
                    text = plot,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).widthIn(max = 840.dp),
                )
            }
        }
        if (state.isSeries) {
            seriesSection(state, onPlayEpisode, onDownloadEpisode, onSelectSeason, onRetryEpisodes)
        }
    }
}

@Composable
private fun DetailHeader(item: VodItem) {
    Box(Modifier.fillMaxWidth()) {
        ArtworkImage(
            url = item.backdropUrl ?: item.posterUrl,
            contentDescription = null,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))),
        )
        Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp).offset(y = 24.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            ArtworkImage(
                url = item.posterUrl,
                contentDescription = item.title,
                modifier = Modifier.width(96.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.width(16.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
    }
    Spacer(Modifier.height(32.dp))
}

/** Gradient-Overlay in gleicher Höhe wie das 16:9-Backdrop. */
private fun Modifier.matchParentSize(): Modifier = fillMaxWidth().aspectRatio(16f / 9f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaSection(item: VodItem) {
    FlowRow(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val style = MaterialTheme.typography.labelLarge
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        item.year?.let { Text(it.toString(), style = style, color = color) }
        item.rating?.takeIf { it > 0 }?.let { rating ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.vod_detail_rating), Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(ratingLabel(rating), style = style, color = color)
            }
        }
        item.durationSec?.takeIf { it > 0 }?.let { Text(runtimeLabel(it), style = style, color = color) }
        item.genre?.takeIf { it.isNotBlank() }?.let { Text(it, style = style, color = color) }
    }
}

@Composable
private fun MovieActions(state: VodDetailUiState, item: VodItem, onPlayMovie: (Long) -> Unit, onDownloadMovie: () -> Unit) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val resume = state.movieProgress
        Button(onClick = { onPlayMovie(item.id) }) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                if (resume != null) {
                    stringResource(R.string.vod_detail_resume, TimeFormat.formatDuration(resume.positionMs))
                } else {
                    stringResource(R.string.vod_detail_play)
                },
            )
        }
        if (item.streamUrl != null) {
            val download = state.movieDownload
            OutlinedButton(onClick = onDownloadMovie, enabled = download.canEnqueue) {
                DownloadStateIcon(download)
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        download == null -> stringResource(R.string.vod_detail_download)
                        download.state == DownloadState.FAILED -> stringResource(R.string.vod_detail_download_again)
                        else -> download.statusLabel()
                    },
                )
            }
        }
    }
    state.movieProgress?.let { progress ->
        LinearProgressIndicator(
            progress = { progress.fraction },
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().widthIn(max = 840.dp),
        )
    }
}

@Composable
private fun SeriesActions(state: VodDetailUiState, onPlayEpisode: (Long) -> Unit) {
    val next = state.nextUp ?: return
    val progress = state.progress[EpisodeMatrix.progressKey(next)]?.takeIf { it.positionMs > 0 && !it.isCompleted }
    Button(
        onClick = { onPlayEpisode(next.id) },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        val code = EpisodeMatrix.code(next)
        Text(
            if (progress != null) {
                stringResource(R.string.vod_detail_resume_episode, code, TimeFormat.formatDuration(progress.positionMs))
            } else {
                stringResource(R.string.vod_detail_play_episode, code)
            },
        )
    }
}

private fun LazyListScope.seriesSection(
    state: VodDetailUiState,
    onPlayEpisode: (Long) -> Unit,
    onDownloadEpisode: (Episode) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRetryEpisodes: () -> Unit,
) {
    when {
        state.episodeLoadState == EpisodeLoadState.LOADING && state.seasons.isEmpty() -> item(key = "episodes-loading") {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.vod_detail_episodes_loading), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        state.episodeLoadState == EpisodeLoadState.FAILED && state.seasons.isEmpty() -> item(key = "episodes-error") {
            EpisodeLoadError(onRetryEpisodes)
        }
        state.seasons.isEmpty() -> item(key = "episodes-empty") {
            Text(
                stringResource(R.string.vod_detail_no_episodes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        else -> {
            if (state.episodeLoadState == EpisodeLoadState.LOADING) {
                item(key = "episodes-refresh") { LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) }
            }
            if (state.episodeLoadState == EpisodeLoadState.FAILED) {
                item(key = "episodes-error") { EpisodeLoadError(onRetryEpisodes) }
            }
            item(key = "seasons") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.seasons, key = { it.season }) { group ->
                        FilterChip(
                            selected = group.season == state.selectedSeason,
                            onClick = { onSelectSeason(group.season) },
                            label = { Text(seasonLabel(group.season)) },
                        )
                    }
                }
            }
            items(state.episodesOfSelectedSeason, key = { "episode-${it.id}" }) { episode ->
                EpisodeRow(
                    episode = episode,
                    progress = state.progress[EpisodeMatrix.progressKey(episode)],
                    download = state.downloads[EpisodeMatrix.progressKey(episode)],
                    isNextUp = episode.id == state.nextUp?.id,
                    onClick = { onPlayEpisode(episode.id) },
                    onDownload = { onDownloadEpisode(episode) },
                )
            }
        }
    }
}

@Composable
private fun seasonLabel(season: Int): String =
    if (season == EpisodeMatrix.SPECIALS_SEASON) {
        stringResource(R.string.vod_detail_specials)
    } else {
        stringResource(R.string.vod_detail_season, season)
    }

@Composable
private fun EpisodeLoadError(onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(R.string.vod_detail_episodes_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry) { Text(stringResource(R.string.vod_retry)) }
    }
}

@Composable
private fun EpisodeRow(
    episode: Episode,
    progress: WatchProgress?,
    download: OfflineDownload?,
    isNextUp: Boolean,
    onClick: () -> Unit,
    onDownload: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(136.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(6.dp))) {
            ArtworkImage(url = episode.thumbnailUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
            if (progress != null && progress.fraction > 0f) {
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = EpisodeMatrix.code(episode) + if (isNextUp) " · " + stringResource(R.string.vod_detail_next_up) else "",
                style = MaterialTheme.typography.labelMedium,
                color = if (isNextUp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = episode.title.ifBlank { stringResource(R.string.vod_detail_episode_fallback, episode.episode) },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val details = listOfNotNull(
                episode.durationSec?.takeIf { it > 0 }?.let { runtimeLabel(it) },
                progress?.takeIf { it.isCompleted }?.let { stringResource(R.string.vod_detail_watched) },
                download?.statusLabel(),
            )
            if (details.isNotEmpty()) {
                Text(
                    details.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onDownload, enabled = download.canEnqueue) {
            DownloadStateIcon(download)
        }
    }
}

@Composable
private fun DownloadStateIcon(download: OfflineDownload?) {
    when (download?.state) {
        null -> Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.vod_detail_download))
        DownloadState.COMPLETED -> Icon(Icons.Filled.DownloadDone, contentDescription = stringResource(R.string.vod_download_completed))
        DownloadState.FAILED -> Icon(Icons.Filled.ErrorOutline, contentDescription = stringResource(R.string.vod_detail_download_failed))
        DownloadState.QUEUED, DownloadState.REMOVING -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        DownloadState.DOWNLOADING, DownloadState.PAUSED -> CircularProgressIndicator(
            progress = { download.percent / 100f },
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
        )
    }
}
