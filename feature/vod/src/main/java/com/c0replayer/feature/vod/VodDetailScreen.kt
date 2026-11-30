package com.c0replayer.feature.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.InfoBadge
import com.c0replayer.core.designsystem.component.POSTER_ASPECT_RATIO
import com.c0replayer.core.designsystem.component.ProgressStrip
import com.c0replayer.core.designsystem.component.SkeletonBox
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassCard
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.glass.GlassThickness
import com.c0replayer.core.designsystem.theme.C0reTheme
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
    VodDetailContent(
        state = state,
        embedded = false,
        onBack = onBack,
        onPlayMovie = onPlayMovie,
        onPlayEpisode = onPlayEpisode,
        onDownloadMovie = viewModel::downloadMovie,
        onDownloadEpisode = viewModel::downloadEpisode,
        onSelectSeason = viewModel::selectSeason,
        onRetryEpisodes = viewModel::retryEpisodes,
    )
}

/** Maximale Breite des Inhalts unter dem Hero (Lesbarkeit auf Tablets/TV). */
private val ContentMaxWidth = 960.dp

/** Höchste Hero-Höhe; darunter folgt das Backdrop dem 16:9-Format der Breite. */
private val HeroMaxHeight = 440.dp

/**
 * Zustandslose Detailansicht (Film oder Serie): großes Backdrop mit Verlauf, Glas-Infokarte mit
 * Primäraktionen (Abspielen/Fortsetzen, Download), bei Serien Staffel-Auswahl und Episodenliste.
 *
 * @param embedded im Zweispalten-Layout des Browsers: ohne Zurück-Taste und System-Insets.
 */
@Composable
internal fun VodDetailContent(
    state: VodDetailUiState,
    embedded: Boolean,
    onBack: () -> Unit,
    onPlayMovie: (Long) -> Unit,
    onPlayEpisode: (Long) -> Unit,
    onDownloadMovie: () -> Unit,
    onDownloadEpisode: (Episode) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRetryEpisodes: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val item = state.item
        when {
            state.isLoading -> DetailSkeleton()
            item == null -> StateContainer {
                EmptyState(
                    icon = Icons.Filled.Movie,
                    title = stringResource(R.string.vod_detail_not_found_title),
                    message = stringResource(R.string.vod_detail_not_found_message),
                    actionLabel = if (embedded) null else stringResource(R.string.vod_back),
                    onAction = if (embedded) null else onBack,
                )
            }
            else -> DetailBody(
                state = state,
                item = item,
                embedded = embedded,
                onPlayMovie = onPlayMovie,
                onPlayEpisode = onPlayEpisode,
                onDownloadMovie = onDownloadMovie,
                onDownloadEpisode = onDownloadEpisode,
                onSelectSeason = onSelectSeason,
                onRetryEpisodes = onRetryEpisodes,
            )
        }
        if (!embedded) {
            GlassSurface(
                state = null,
                shape = CircleShape,
                thickness = GlassThickness.Thin,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(C0reTheme.spacing.s),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.c0reFocusIndication(shape = CircleShape)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.vod_back))
                }
            }
        }
    }
}

@Composable
private fun DetailBody(
    state: VodDetailUiState,
    item: VodItem,
    embedded: Boolean,
    onPlayMovie: (Long) -> Unit,
    onPlayEpisode: (Long) -> Unit,
    onDownloadMovie: () -> Unit,
    onDownloadEpisode: (Episode) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRetryEpisodes: () -> Unit,
) {
    val spacing = C0reTheme.spacing
    val primaryAction = remember { FocusRequester() }
    InitialFocus(primaryAction, ready = true)
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .then(if (embedded) Modifier else Modifier.navigationBarsPadding()),
        contentPadding = PaddingValues(bottom = spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "hero", contentType = "hero") { Hero(item) }
        item(key = "info", contentType = "info") {
            GlassCard(
                modifier = Modifier
                    .padding(horizontal = spacing.l)
                    .widthIn(max = ContentMaxWidth)
                    .fillMaxWidth(),
                thickness = GlassThickness.Regular,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                    MetaRow(item)
                    if (state.isBlocked) {
                        Text(
                            text = stringResource(R.string.vod_detail_blocked_kids),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (state.isSeries) {
                        SeriesActions(state, onPlayEpisode, primaryAction)
                    } else {
                        MovieActions(state, item, onPlayMovie, onDownloadMovie, primaryAction)
                    }
                    item.plot?.takeIf { it.isNotBlank() }?.let { plot ->
                        Text(
                            text = plot,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        if (state.isSeries && !state.isBlocked) {
            seriesSection(state, onPlayEpisode, onDownloadEpisode, onSelectSeason, onRetryEpisodes)
        }
    }
}

/** Backdrop über die volle Breite mit Verlauf in den Hintergrund; Poster und Titel unten links. */
@Composable
private fun Hero(item: VodItem) {
    val spacing = C0reTheme.spacing
    val background = MaterialTheme.colorScheme.background
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val heroHeight = min(maxWidth * HERO_ASPECT, HeroMaxHeight)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = heroHeight),
        ) {
            ArtworkImage(
                url = item.backdropUrl ?: item.posterUrl,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            HERO_FADE_START to background.copy(alpha = 0.55f),
                            1f to background,
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .widthIn(max = ContentMaxWidth)
                    .padding(horizontal = spacing.l, vertical = spacing.m),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(spacing.l),
            ) {
                ArtworkImage(
                    url = item.posterUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .width(PosterWidth)
                        .aspectRatio(POSTER_ASPECT_RATIO)
                        .clip(MaterialTheme.shapes.medium),
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
            }
        }
    }
}

private const val HERO_ASPECT = 9f / 16f
private const val HERO_FADE_START = 0.55f
private val PosterWidth = 104.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaRow(item: VodItem) {
    val spacing = C0reTheme.spacing
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        val style = MaterialTheme.typography.labelLarge
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        item.year?.let { Text(it.toString(), style = style, color = color) }
        item.rating?.takeIf { it > 0 }?.let { rating ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = stringResource(R.string.vod_detail_rating),
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(ratingLabel(rating), style = style, color = color)
            }
        }
        item.durationSec?.takeIf { it > 0 }?.let { Text(runtimeLabel(it), style = style, color = color) }
        item.genre?.takeIf { it.isNotBlank() }?.let { genre ->
            InfoBadge(
                text = genre,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovieActions(
    state: VodDetailUiState,
    item: VodItem,
    onPlayMovie: (Long) -> Unit,
    onDownloadMovie: () -> Unit,
    primaryAction: FocusRequester,
) {
    val spacing = C0reTheme.spacing
    val resume = state.movieProgress
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
        verticalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        Button(
            onClick = { onPlayMovie(item.id) },
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            modifier = Modifier
                .focusRequester(primaryAction)
                .c0reFocusIndication(shape = CircleShape),
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Text(
                text = if (resume != null) {
                    stringResource(R.string.vod_detail_resume, TimeFormat.formatDuration(resume.positionMs))
                } else {
                    stringResource(R.string.vod_detail_play)
                },
                modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
            )
        }
        if (item.streamUrl != null) {
            val download = state.movieDownload
            OutlinedButton(
                onClick = onDownloadMovie,
                enabled = download.canEnqueue,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                modifier = Modifier.c0reFocusIndication(shape = CircleShape),
            ) {
                DownloadStateIcon(download, decorative = true)
                Text(
                    text = when {
                        download == null -> stringResource(R.string.vod_detail_download)
                        download.state == DownloadState.FAILED -> stringResource(R.string.vod_detail_download_again)
                        else -> download.statusLabel()
                    },
                    modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
                )
            }
        }
    }
    resume?.let { progress -> ProgressStrip(progress = progress.fraction) }
}

@Composable
private fun SeriesActions(state: VodDetailUiState, onPlayEpisode: (Long) -> Unit, primaryAction: FocusRequester) {
    val next = state.nextUp ?: return
    val progress = state.progress[EpisodeMatrix.progressKey(next)]?.takeIf { it.positionMs > 0 && !it.isCompleted }
    Button(
        onClick = { onPlayEpisode(next.id) },
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        modifier = Modifier
            .focusRequester(primaryAction)
            .c0reFocusIndication(shape = CircleShape),
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        val code = EpisodeMatrix.code(next)
        Text(
            text = if (progress != null) {
                stringResource(R.string.vod_detail_resume_episode, code, TimeFormat.formatDuration(progress.positionMs))
            } else {
                stringResource(R.string.vod_detail_play_episode, code)
            },
            modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
        )
    }
    progress?.let { ProgressStrip(progress = it.fraction) }
}

private fun LazyListScope.seriesSection(
    state: VodDetailUiState,
    onPlayEpisode: (Long) -> Unit,
    onDownloadEpisode: (Episode) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRetryEpisodes: () -> Unit,
) {
    when {
        state.episodeLoadState == EpisodeLoadState.LOADING && state.seasons.isEmpty() -> {
            items(count = EPISODE_SKELETONS, key = { "episode-skeleton-$it" }, contentType = { "episode-skeleton" }) {
                EpisodeSkeleton()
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
                modifier = Modifier
                    .widthIn(max = ContentMaxWidth)
                    .fillMaxWidth()
                    .padding(C0reTheme.spacing.l),
            )
        }
        else -> {
            if (state.episodeLoadState == EpisodeLoadState.LOADING) {
                item(key = "episodes-refresh") {
                    LinearProgressIndicator(
                        Modifier
                            .widthIn(max = ContentMaxWidth)
                            .fillMaxWidth()
                            .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s),
                    )
                }
            }
            if (state.episodeLoadState == EpisodeLoadState.FAILED) {
                item(key = "episodes-error") { EpisodeLoadError(onRetryEpisodes) }
            }
            item(key = "seasons", contentType = "seasons") {
                val spacing = C0reTheme.spacing
                val chipShape = FilterChipDefaults.shape
                LazyRow(
                    modifier = Modifier.widthIn(max = ContentMaxWidth),
                    contentPadding = PaddingValues(horizontal = spacing.l, vertical = spacing.m),
                    horizontalArrangement = Arrangement.spacedBy(spacing.s),
                ) {
                    items(state.seasons, key = { it.season }) { group ->
                        FilterChip(
                            selected = group.season == state.selectedSeason,
                            onClick = { onSelectSeason(group.season) },
                            label = { Text(seasonLabel(group.season)) },
                            modifier = Modifier.c0reFocusIndication(shape = chipShape, focusedScale = 1f),
                        )
                    }
                }
            }
            items(state.episodesOfSelectedSeason, key = { "episode-${it.id}" }, contentType = { "episode" }) { episode ->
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

private const val EPISODE_SKELETONS = 4

@Composable
private fun seasonLabel(season: Int): String =
    if (season == EpisodeMatrix.SPECIALS_SEASON) {
        stringResource(R.string.vod_detail_specials)
    } else {
        stringResource(R.string.vod_detail_season, season)
    }

@Composable
private fun EpisodeLoadError(onRetry: () -> Unit) {
    val spacing = C0reTheme.spacing
    Row(
        modifier = Modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = spacing.l, vertical = spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Text(
            stringResource(R.string.vod_detail_episodes_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onRetry,
            modifier = Modifier.c0reFocusIndication(shape = MaterialTheme.shapes.small, focusedScale = 1f),
        ) { Text(stringResource(R.string.vod_retry)) }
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
    val spacing = C0reTheme.spacing
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = Modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = spacing.s, vertical = spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 72.dp)
                .c0reFocusIndication(shape = shape, focusedScale = 1f)
                .clip(shape)
                .clickable(onClick = onClick)
                .semantics(mergeDescendants = true) {}
                .padding(spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            Box(
                Modifier
                    .width(EpisodeThumbWidth)
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.small),
            ) {
                ArtworkImage(url = episode.thumbnailUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
                if (progress != null && progress.fraction > 0f) {
                    ProgressStrip(
                        progress = progress.fraction,
                        trackColor = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(spacing.xs),
                    )
                }
            }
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
        }
        IconButton(
            onClick = onDownload,
            enabled = download.canEnqueue,
            modifier = Modifier.c0reFocusIndication(shape = CircleShape),
        ) {
            DownloadStateIcon(download, decorative = false)
        }
    }
}

private val EpisodeThumbWidth = 128.dp

/**
 * Download-Symbol je Zustand. [decorative] = true, wenn daneben ohnehin ein Text steht (Button mit Beschriftung);
 * sonst trägt das Symbol die Beschreibung für Screenreader.
 */
@Composable
private fun DownloadStateIcon(download: OfflineDownload?, decorative: Boolean) {
    val iconModifier = Modifier.size(ButtonDefaults.IconSize)
    fun description(text: String): String? = if (decorative) null else text
    when (download?.state) {
        null -> Icon(Icons.Filled.Download, contentDescription = description(stringResource(R.string.vod_detail_download)), modifier = iconModifier)
        DownloadState.COMPLETED ->
            Icon(Icons.Filled.DownloadDone, contentDescription = description(stringResource(R.string.vod_download_completed)), modifier = iconModifier)
        DownloadState.FAILED ->
            Icon(Icons.Filled.ErrorOutline, contentDescription = description(stringResource(R.string.vod_detail_download_failed)), modifier = iconModifier)
        DownloadState.QUEUED, DownloadState.REMOVING -> CircularProgressIndicator(iconModifier, strokeWidth = 2.dp)
        DownloadState.DOWNLOADING, DownloadState.PAUSED -> CircularProgressIndicator(
            progress = { download.percent / 100f },
            modifier = iconModifier,
            strokeWidth = 2.dp,
        )
    }
}

/** Lade-Layout in Form der Detailseite (Hero, Titel, Aktionen) statt eines Spinners. */
@Composable
private fun DetailSkeleton() {
    val spacing = C0reTheme.spacing
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(spacing.l),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SkeletonBox(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f, matchHeightConstraintsFirst = false)
                .heightIn(max = HeroMaxHeight),
            shape = MaterialTheme.shapes.extraSmall,
        )
        Column(
            modifier = Modifier
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = spacing.l),
            verticalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            SkeletonBox(Modifier.fillMaxWidth(0.6f).height(28.dp))
            SkeletonBox(Modifier.fillMaxWidth(0.4f).height(16.dp))
            SkeletonBox(Modifier.width(160.dp).height(40.dp), shape = CircleShape)
            SkeletonBox(Modifier.fillMaxWidth().height(64.dp))
        }
    }
}

@Composable
private fun EpisodeSkeleton() {
    val spacing = C0reTheme.spacing
    Row(
        modifier = Modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = spacing.l, vertical = spacing.s),
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBox(Modifier.width(EpisodeThumbWidth).aspectRatio(16f / 9f))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
            SkeletonBox(Modifier.fillMaxWidth(0.3f).height(12.dp))
            SkeletonBox(Modifier.fillMaxWidth(0.8f).height(16.dp))
        }
    }
}
