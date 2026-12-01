package com.c0replayer.feature.vod

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.layout.horizontalPadding
import com.c0replayer.core.designsystem.layout.verticalOnly
import com.c0replayer.core.designsystem.layout.verticalPadding
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import androidx.compose.animation.core.tween
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.component.GlassTopBar
import com.c0replayer.core.designsystem.component.ErrorState
import com.c0replayer.core.designsystem.component.POSTER_ASPECT_RATIO
import com.c0replayer.core.designsystem.component.PosterCard
import com.c0replayer.core.designsystem.component.SkeletonBox
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.VodItem

/**
 * VOD-Browser mit ViewModel. Auf Expanded-Breite (Tablet, Foldable offen, TV) stehen Raster und Detail
 * nebeneinander; sonst öffnet ein Tipp die Detailseite über [onOpenDetail].
 *
 * [onPlayMovie]/[onPlayEpisode] werden nur im Zweispalten-Layout gebraucht (Wiedergabe direkt aus dem
 * Detailbereich). Fehlen sie, öffnet die Wiedergabe-Aktion dort die vollständige Detailseite.
 */
@Composable
fun VodBrowserRoute(
    onOpenDetail: (vodId: Long) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSearch: () -> Unit,
    onPlayMovie: ((vodId: Long) -> Unit)? = null,
    onPlayEpisode: ((episodeId: Long) -> Unit)? = null,
) {
    val viewModel: VodBrowserViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pinRequest by viewModel.pinRequest.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsLazyPagingItems()
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val twoPane = VodLayout.isTwoPane(maxWidth)
        VodBrowserContent(
            state = state,
            items = items,
            twoPane = twoPane,
            selectedId = selectedId,
            onOpenSearch = onOpenSearch,
            profileSlot = { ProfileSwitcherSlot(viewModel.profileSwitch) },
            onSelect = viewModel::select,
            onOpenItem = { id -> if (twoPane) selectedId = id else onOpenDetail(id) },
            onOpenDownloads = onOpenDownloads,
            onUnlock = viewModel::requestUnlock,
            onLockAgain = viewModel::lockAgain,
            onRetry = items::retry,
            detailPane = { id ->
                VodDetailPane(
                    vodId = id,
                    onPlayMovie = onPlayMovie ?: onOpenDetail,
                    onPlayEpisode = onPlayEpisode ?: { onOpenDetail(id) },
                )
            },
        )
    }
    pinRequest?.let { request ->
        VodPinDialog(lastResult = request.lastResult, onSubmit = viewModel::submitPin, onDismiss = viewModel::dismissPin)
    }
}

/** Detailbereich im Zweispalten-Layout: eigenes ViewModel (Schlüssel), gleiche Oberfläche wie die Detailseite. */
@Composable
private fun VodDetailPane(vodId: Long, onPlayMovie: (Long) -> Unit, onPlayEpisode: (Long) -> Unit) {
    val viewModel: VodDetailViewModel = hiltViewModel(key = DETAIL_PANE_KEY)
    LaunchedEffect(vodId) { viewModel.load(vodId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    VodDetailContent(
        state = state,
        embedded = true,
        onBack = {},
        onPlayMovie = onPlayMovie,
        onPlayEpisode = onPlayEpisode,
        onDownloadMovie = viewModel::downloadMovie,
        onDownloadEpisode = viewModel::downloadEpisode,
        onSelectSeason = viewModel::selectSeason,
        onRetryEpisodes = viewModel::retryEpisodes,
    )
}

private const val DETAIL_PANE_KEY = "vod-detail-pane"

/**
 * Zustandslose Oberfläche des VOD-Browsers (testbar mit Fake-State).
 *
 * @param twoPane Liste und [detailPane] nebeneinander (Expanded-Breite).
 * @param selectedId im Zweispalten-Layout gewählter Titel.
 */
@Composable
internal fun VodBrowserContent(
    state: VodBrowserUiState,
    items: LazyPagingItems<VodItem>,
    twoPane: Boolean,
    selectedId: Long?,
    onOpenSearch: () -> Unit,
    onSelect: (VodSelection) -> Unit,
    onOpenItem: (Long) -> Unit,
    onOpenDownloads: () -> Unit,
    onUnlock: () -> Unit,
    onLockAgain: () -> Unit,
    onRetry: () -> Unit,
    detailPane: @Composable (Long) -> Unit,
    profileSlot: @Composable () -> Unit = {},
) {
    Scaffold(
        topBar = {
            GlassTopBar(
                title = stringResource(if (state.kind == ContentKind.SERIES) R.string.vod_tab_series else R.string.vod_tab_movies),
                actions = {
                    Row(modifier = Modifier.padding(end = C0reTheme.spacing.l - C0reTheme.spacing.s), verticalAlignment = Alignment.CenterVertically) {
                    if (state.unlocked && state.lockedCategoryIds.isNotEmpty()) {
                        GlassIconButton(
                            icon = Icons.Filled.LockOpen,
                            contentDescription = stringResource(R.string.vod_lock_again),
                            onClick = onLockAgain,
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Filled.Download,
                        contentDescription = stringResource(R.string.vod_downloads),
                        onClick = onOpenDownloads,
                    )
                    GlassIconButton(
                        icon = C0reIcons.Search,
                        contentDescription = stringResource(R.string.vod_search),
                        onClick = onOpenSearch,
                    )
                    profileSlot()
                    }
                },
            )
        },
    ) { padding ->
        Row(
            Modifier
                .fillMaxSize()
                .horizontalPadding(padding),
        ) {
            Column(if (twoPane) Modifier.weight(VodLayout.LIST_PANE_FRACTION) else Modifier.fillMaxWidth()) {
                BrowserList(state, items, onSelect, onOpenItem, onUnlock, onRetry, contentPadding = padding.verticalOnly())
            }
            if (twoPane) {
                VerticalDivider(Modifier.verticalPadding(padding))
                Box(
                    Modifier
                        .weight(1f - VodLayout.LIST_PANE_FRACTION)
                        .fillMaxHeight()
                        .verticalPadding(padding),
                ) {
                    if (selectedId != null) {
                        detailPane(selectedId)
                    } else {
                        StateContainer {
                            EmptyState(
                                icon = Icons.Filled.TouchApp,
                                title = stringResource(R.string.vod_select_title_title),
                                message = stringResource(R.string.vod_select_title_message),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserList(
    state: VodBrowserUiState,
    items: LazyPagingItems<VodItem>,
    onSelect: (VodSelection) -> Unit,
    onOpenItem: (Long) -> Unit,
    onUnlock: () -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
) {
    // Kategorie-Chips sind fixiert (keine Listenelemente): sie tragen das obere Padding, das Raster das untere.
    Spacer(Modifier.height(contentPadding.calculateTopPadding()))
    CategoryChips(
        categories = state.categories,
        lockedIds = state.lockedCategoryIds,
        selection = state.selection,
        onSelect = onSelect,
    )
    val bottomPadding = contentPadding.calculateBottomPadding()
    Box(Modifier.fillMaxSize()) {
        when (VodGridStatuses.of(state, items.itemCount, items.loadState.refresh)) {
            VodGridStatus.LOADING -> Box(Modifier.fillMaxSize().padding(bottom = bottomPadding)) { PosterGridSkeleton() }
            VodGridStatus.NO_CONTENT -> StateContainer {
                EmptyState(
                    icon = Icons.Filled.VideoLibrary,
                    title = stringResource(R.string.vod_no_content_title),
                    message = stringResource(R.string.vod_no_content_message),
                )
            }
            VodGridStatus.LOCKED -> StateContainer {
                EmptyState(
                    icon = Icons.Filled.Lock,
                    title = stringResource(R.string.vod_category_locked_title),
                    message = stringResource(R.string.vod_category_locked_message),
                    actionLabel = stringResource(R.string.vod_unlock_with_pin),
                    onAction = onUnlock,
                )
            }
            VodGridStatus.ERROR -> StateContainer {
                ErrorState(
                    message = stringResource(R.string.vod_load_failed),
                    onRetry = onRetry,
                    retryLabel = stringResource(R.string.vod_retry),
                )
            }
            VodGridStatus.EMPTY -> StateContainer {
                EmptyState(
                    icon = Icons.Filled.Movie,
                    title = stringResource(R.string.vod_no_titles_title),
                    message = stringResource(
                        when {
                            state.selection != VodSelection.New -> R.string.vod_category_empty
                            state.kind == ContentKind.SERIES -> R.string.vod_no_new_series
                            else -> R.string.vod_no_new_movies
                        },
                    ),
                )
            }
            VodGridStatus.CONTENT -> PosterGrid(items, onOpenItem, onRetry, bottomPadding = bottomPadding)
        }
    }
}

@Composable
private fun CategoryChips(
    categories: List<Category>,
    lockedIds: Set<Long>,
    selection: VodSelection,
    onSelect: (VodSelection) -> Unit,
) {
    val spacing = C0reTheme.spacing
    LazyRow(
        contentPadding = PaddingValues(horizontal = spacing.l, vertical = spacing.s),
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        item(key = "new") {
            GlassChip(
                selected = selection == VodSelection.New,
                onClick = { onSelect(VodSelection.New) },
                label = stringResource(R.string.vod_filter_new),
                leadingIcon = null,
            )
        }
        items(categories, key = { it.id }, contentType = { "VodBrowserScreen-categories" }) { category ->
            GlassChip(
                selected = selection == VodSelection.InCategory(category.id),
                onClick = { onSelect(VodSelection.InCategory(category.id)) },
                label = category.displayName,
                leadingIcon = if (category.id in lockedIds) Icons.Filled.Lock else null,
            )
        }
    }
}

/** Mindestbreite einer Rasterzelle; die Spaltenzahl passt sich der Breite an (Phone 2–3, Tablet/TV 5+). */
private val PosterMinWidth = 110.dp

@Composable
private fun PosterGrid(
    pagingItems: LazyPagingItems<VodItem>,
    onOpenItem: (Long) -> Unit,
    onRetry: () -> Unit,
    bottomPadding: Dp = 0.dp,
) {
    val spacing = C0reTheme.spacing
    val firstItem = remember { FocusRequester() }
    InitialFocus(firstItem, ready = pagingItems.itemCount > 0)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(PosterMinWidth),
        state = rememberLazyGridState(),
        contentPadding = PaddingValues(
            start = spacing.l,
            top = spacing.l,
            end = spacing.l,
            bottom = spacing.l + bottomPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
        verticalArrangement = Arrangement.spacedBy(spacing.l),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(
            count = pagingItems.itemCount,
            key = pagingItems.itemKey { it.id },
            contentType = pagingItems.itemContentType { POSTER_CONTENT_TYPE },
        ) { index ->
            val item = pagingItems[index]
            if (item != null) {
                PosterCard(
                    title = item.title,
                    imageModel = item.posterUrl,
                    onClick = { onOpenItem(item.id) },
                    subtitle = item.year?.toString(),
                    badge = ratingBadge(item.rating),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(fadeInSpec = tween(FADE_IN_MS), placementSpec = null, fadeOutSpec = null)
                        .then(if (index == 0) Modifier.focusRequester(firstItem) else Modifier),
                )
            } else {
                SkeletonBox(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(POSTER_ASPECT_RATIO),
                )
            }
        }
        when (pagingItems.loadState.append) {
            is LoadState.Loading -> item(key = "append-loading", span = { GridItemSpan(maxLineSpan) }, contentType = "append") {
                SkeletonBox(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = spacing.s)
                        .aspectRatio(8f),
                )
            }
            is LoadState.Error -> item(key = "append-error", span = { GridItemSpan(maxLineSpan) }, contentType = "append") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.s),
                ) {
                    Icon(C0reIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = stringResource(R.string.vod_load_more_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    GlassButton(onClick = onRetry, style = GlassButtonStyle.Secondary) { Text(stringResource(R.string.vod_retry)) }
                }
            }
            is LoadState.NotLoading -> Unit
        }
    }
}

private const val FADE_IN_MS = 280
private const val POSTER_CONTENT_TYPE = "vod-poster"

/** Lade-Layout in Form des Rasters statt eines Spinners. */
@Composable
private fun PosterGridSkeleton() {
    val spacing = C0reTheme.spacing
    LazyVerticalGrid(
        columns = GridCells.Adaptive(PosterMinWidth),
        contentPadding = PaddingValues(spacing.l),
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
        verticalArrangement = Arrangement.spacedBy(spacing.l),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize(),
    ) {
        items(count = SKELETON_COUNT, contentType = { "skeleton" }) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                SkeletonBox(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(POSTER_ASPECT_RATIO),
                    shape = MaterialTheme.shapes.medium,
                )
                SkeletonBox(
                    Modifier
                        .fillMaxWidth(0.7f)
                        .aspectRatio(SKELETON_LINE_RATIO),
                )
            }
        }
    }
}

private const val SKELETON_COUNT = 18
private const val SKELETON_LINE_RATIO = 8f
