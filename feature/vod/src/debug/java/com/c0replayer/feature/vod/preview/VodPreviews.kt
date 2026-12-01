package com.c0replayer.feature.vod.preview

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.c0replayer.core.designsystem.component.ProfileChoice
import com.c0replayer.core.designsystem.component.ProfileSwitcherButton
import com.c0replayer.core.designsystem.preview.C0reDevicePreviews
import com.c0replayer.core.designsystem.preview.C0reFontScalePreviews
import com.c0replayer.core.designsystem.preview.C0reLocalePreviews
import com.c0replayer.core.designsystem.preview.C0rePreviewTheme
import com.c0replayer.core.designsystem.preview.C0reThemePreviews
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.OfflineDownload
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.feature.vod.DownloadsContent
import com.c0replayer.feature.vod.DownloadsUiState
import com.c0replayer.feature.vod.EpisodeMatrix
import com.c0replayer.feature.vod.VodBrowserContent
import com.c0replayer.feature.vod.VodBrowserUiState
import com.c0replayer.feature.vod.VodDetailContent
import com.c0replayer.feature.vod.VodDetailUiState
import com.c0replayer.feature.vod.VodLayout
import kotlinx.coroutines.flow.flowOf

// Deterministische Beispieldaten ohne echte Titel oder URLs (BYOC, CLAUDE.md Abschnitt 1).
private val categories = listOf(
    Category(id = 1, sourceId = 1, remoteId = "1", name = "Action", kind = ContentKind.MOVIE),
    Category(id = 2, sourceId = 1, remoteId = "2", name = "Family", kind = ContentKind.MOVIE),
    Category(id = 3, sourceId = 1, remoteId = "3", name = "Documentary", kind = ContentKind.MOVIE),
)

private val browserState = VodBrowserUiState(
    kind = ContentKind.MOVIE,
    categories = categories,
    lockedCategoryIds = setOf(2),
    isLoading = false,
)

private val movies = (1L..12L).map { id ->
    VodItem(
        id = id,
        sourceId = 1,
        categoryId = 1,
        remoteId = "m$id",
        kind = ContentKind.MOVIE,
        title = if (id == 3L) "Sample Movie With A Very Long Title That Wraps" else "Sample Movie $id",
        year = 2020 + (id % 6).toInt(),
        rating = if (id % 3 == 0L) null else 6.0 + id % 4,
    )
}

private val movie = movies.first().copy(
    plot = "A neutral placeholder description for previews. It spans a few lines to show the text layout.",
    durationSec = 6_300,
    genre = "Action",
    streamUrl = "https://example.invalid/movie.mp4",
)

private val movieDetail = VodDetailUiState(
    isLoading = false,
    item = movie,
    progress = mapOf(
        WatchProgress.keyFor(ProgressType.MOVIE, movie.id) to WatchProgress(
            contentKey = WatchProgress.keyFor(ProgressType.MOVIE, movie.id),
            type = ProgressType.MOVIE,
            itemId = movie.id,
            title = movie.title,
            streamUrl = "https://example.invalid/movie.mp4",
            positionMs = 1_800_000,
            durationMs = 6_300_000,
            updatedAt = 0,
        ),
    ),
)

private val series = VodItem(
    id = 100,
    sourceId = 1,
    remoteId = "s100",
    kind = ContentKind.SERIES,
    title = "Sample Series",
    plot = "Placeholder series description.",
    year = 2024,
    rating = 8.1,
    genre = "Drama",
)

private val episodes = (1..4).map { number ->
    Episode(
        id = 1_000L + number,
        seriesId = series.id,
        sourceId = 1,
        remoteId = "e$number",
        season = 1,
        episode = number,
        title = "Episode title $number",
        streamUrl = "https://example.invalid/e$number.mp4",
        durationSec = 2_700,
    )
}

private val seriesDetail = VodDetailUiState(
    isLoading = false,
    item = series,
    seasons = EpisodeMatrix.group(episodes),
    selectedSeason = 1,
    nextUp = episodes.first(),
)

private val downloads = listOf(
    OfflineDownload(
        id = "d1",
        contentKey = "movie:1",
        title = "Sample Movie 1",
        uri = "https://example.invalid/d1",
        state = DownloadState.COMPLETED,
        bytesDownloaded = 1_500_000_000,
        totalBytes = 1_500_000_000,
    ),
    OfflineDownload(
        id = "d2",
        contentKey = "episode:1001",
        title = "Sample Series - S01E01",
        uri = "https://example.invalid/d2",
        state = DownloadState.PAUSED,
        bytesDownloaded = 300_000_000,
        totalBytes = 900_000_000,
    ),
    OfflineDownload(
        id = "d3",
        contentKey = "movie:2",
        title = "Sample Movie 2",
        uri = "https://example.invalid/d3",
        state = DownloadState.FAILED,
    ),
)

@Composable
private fun BrowserFixture() {
    val paging = flowOf(PagingData.from(movies)).collectAsLazyPagingItems()
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val twoPane = VodLayout.isTwoPane(maxWidth)
            VodBrowserContent(
                state = browserState,
                items = paging,
                twoPane = twoPane,
                selectedId = if (twoPane) movies.firstOrNull()?.id else null,
                onOpenSearch = {},
                onSelect = {},
                onOpenItem = {},
                onOpenDownloads = {},
                onUnlock = {},
                onLockAgain = {},
                onRetry = {},
                profileSlot = { ProfileSwitcherButton(active = ProfileChoice(1L, "Max", false), onClick = {}) },
                detailPane = { DetailFixture(movieDetail, embedded = true) },
            )
        }
    }
}

@Composable
private fun DetailFixture(state: VodDetailUiState, embedded: Boolean) {
    VodDetailContent(
        state = state,
        embedded = embedded,
        onBack = {},
        onPlayMovie = {},
        onPlayEpisode = {},
        onDownloadMovie = {},
        onDownloadEpisode = {},
        onSelectSeason = {},
        onRetryEpisodes = {},
    )
}

@C0reDevicePreviews
@C0reThemePreviews
@Composable
fun VodBrowserDevicesPreview() = C0rePreviewTheme { BrowserFixture() }

@C0reLocalePreviews
@C0reFontScalePreviews
@Composable
fun VodBrowserLocaleFontPreview() = C0rePreviewTheme { BrowserFixture() }

@C0reThemePreviews
@Composable
fun VodSeriesDetailPreview() = C0rePreviewTheme {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        DetailFixture(seriesDetail, embedded = false)
    }
}

@C0reThemePreviews
@Composable
fun VodDownloadsPreview() = C0rePreviewTheme {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        DownloadsContent(
            state = DownloadsUiState(isLoading = false, downloads = downloads),
            onBack = {},
            onPlay = {},
            onRemove = {},
            onPauseAll = {},
            onResumeAll = {},
        )
    }
}
