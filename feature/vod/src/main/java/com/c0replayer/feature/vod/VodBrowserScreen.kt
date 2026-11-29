package com.c0replayer.feature.vod

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FiberNew
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.VodItem

@Composable
fun VodBrowserRoute(onOpenDetail: (vodId: Long) -> Unit, onOpenDownloads: () -> Unit) {
    val viewModel: VodBrowserViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pinRequest by viewModel.pinRequest.collectAsStateWithLifecycle()
    VodBrowserScreen(
        state = state,
        onSelectKind = viewModel::selectKind,
        onSelect = viewModel::select,
        onOpenDetail = onOpenDetail,
        onOpenDownloads = onOpenDownloads,
        onUnlock = viewModel::requestUnlock,
        onLockAgain = viewModel::lockAgain,
    )
    pinRequest?.let { request ->
        VodPinDialog(lastResult = request.lastResult, onSubmit = viewModel::submitPin, onDismiss = viewModel::dismissPin)
    }
}

private val tabs = listOf(ContentKind.MOVIE to R.string.vod_tab_movies, ContentKind.SERIES to R.string.vod_tab_series)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VodBrowserScreen(
    state: VodBrowserUiState,
    onSelectKind: (ContentKind) -> Unit,
    onSelect: (VodSelection) -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenDownloads: () -> Unit,
    onUnlock: () -> Unit = {},
    onLockAgain: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.vod_nav_label)) },
                actions = {
                    if (state.unlocked && state.lockedCategoryIds.isNotEmpty()) {
                        IconButton(onClick = onLockAgain) {
                            Icon(Icons.Filled.LockOpen, contentDescription = stringResource(R.string.vod_lock_again))
                        }
                    }
                    IconButton(onClick = onOpenDownloads) {
                        Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.vod_downloads))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tabs.indexOfFirst { it.first == state.kind }.coerceAtLeast(0)) {
                tabs.forEach { (kind, labelRes) ->
                    Tab(
                        selected = state.kind == kind,
                        onClick = { onSelectKind(kind) },
                        text = { Text(stringResource(labelRes)) },
                    )
                }
            }
            CategoryChips(
                categories = state.categories,
                lockedIds = state.lockedCategoryIds,
                selection = state.selection,
                onSelect = onSelect,
            )
            Box(Modifier.fillMaxSize()) {
                when {
                    state.hasNoContent -> EmptyState(
                        icon = Icons.Filled.VideoLibrary,
                        title = stringResource(R.string.vod_no_content_title),
                        message = stringResource(R.string.vod_no_content_message),
                    )
                    state.selectionLocked -> Column(
                        Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyState(
                            icon = Icons.Filled.Lock,
                            title = stringResource(R.string.vod_category_locked_title),
                            message = stringResource(R.string.vod_category_locked_message),
                        )
                        Button(onClick = onUnlock) { Text(stringResource(R.string.vod_unlock_with_pin)) }
                    }
                    state.isLoading && state.items.isEmpty() ->
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    state.items.isEmpty() -> EmptyState(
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
                    else -> PosterGrid(state.items, onOpenDetail)
                }
            }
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
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "new") {
            FilterChip(
                selected = selection == VodSelection.New,
                onClick = { onSelect(VodSelection.New) },
                label = { Text(stringResource(R.string.vod_filter_new)) },
                leadingIcon = { Icon(Icons.Filled.FiberNew, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) },
            )
        }
        items(categories, key = { it.id }) { category ->
            val locked = category.id in lockedIds
            FilterChip(
                selected = selection == VodSelection.InCategory(category.id),
                onClick = { onSelect(VodSelection.InCategory(category.id)) },
                label = { Text(category.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = if (locked) {
                    { Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.vod_locked), Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun PosterGrid(items: List<VodItem>, onOpenDetail: (Long) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(120.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items, key = { it.id }) { item ->
            PosterCard(item, onClick = { onOpenDetail(item.id) })
        }
    }
}

@Composable
private fun PosterCard(item: VodItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        Box {
            ArtworkImage(
                url = item.posterUrl,
                contentDescription = item.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(8.dp)),
            )
            item.rating?.takeIf { it > 0 }?.let { rating ->
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(bottomStart = 8.dp, topEnd = 8.dp),
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(ratingLabel(rating), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        item.year?.let {
            Text(it.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
