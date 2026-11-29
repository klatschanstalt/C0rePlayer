package com.c0replayer.feature.vod

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.LoadingIndicator
import com.c0replayer.core.designsystem.component.POSTER_ASPECT_RATIO
import com.c0replayer.core.designsystem.component.ProgressStrip
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.OfflineDownload

@Composable
fun DownloadsRoute(onBack: () -> Unit, onPlay: (contentKey: String) -> Unit) {
    val viewModel: DownloadsViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DownloadsContent(
        state = state,
        onBack = onBack,
        onPlay = onPlay,
        onRemove = viewModel::remove,
        onPauseAll = viewModel::pauseAll,
        onResumeAll = viewModel::resumeAll,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadsContent(
    state: DownloadsUiState,
    onBack: () -> Unit,
    onPlay: (String) -> Unit,
    onRemove: (OfflineDownload) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
) {
    var pendingRemoval by remember { mutableStateOf<OfflineDownload?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.vod_downloads)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.c0reFocusIndication(shape = CircleShape)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.vod_back))
                    }
                },
                actions = {
                    if (state.hasActive) {
                        IconButton(onClick = onPauseAll, modifier = Modifier.c0reFocusIndication(shape = CircleShape)) { Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.vod_downloads_pause_all)) }
                    }
                    if (state.hasPaused) {
                        IconButton(onClick = onResumeAll, modifier = Modifier.c0reFocusIndication(shape = CircleShape)) { Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.vod_downloads_resume_all)) }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> LoadingIndicator(
                    label = stringResource(R.string.vod_downloads_loading),
                    modifier = Modifier.align(Alignment.Center),
                )
                state.downloads.isEmpty() -> StateContainer {
                    EmptyState(
                        icon = Icons.Filled.DownloadForOffline,
                        title = stringResource(R.string.vod_downloads_empty_title),
                        message = stringResource(R.string.vod_downloads_empty_message),
                    )
                }
                else -> LazyColumn(contentPadding = PaddingValues(vertical = C0reTheme.spacing.s)) {
                    items(state.downloads, key = { it.id }) { download ->
                        DownloadRow(
                            download = download,
                            onClick = { onPlay(download.contentKey) },
                            onRemove = { pendingRemoval = download },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    pendingRemoval?.let { download ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text(stringResource(R.string.vod_downloads_delete_title)) },
            text = { Text(stringResource(R.string.vod_downloads_delete_message, download.title)) },
            confirmButton = {
                TextButton(onClick = {
                    onRemove(download)
                    pendingRemoval = null
                }) { Text(stringResource(R.string.vod_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) { Text(stringResource(R.string.vod_cancel)) }
            },
        )
    }
}

@Composable
private fun DownloadRow(download: OfflineDownload, onClick: () -> Unit, onRemove: () -> Unit) {
    val playable = download.state == DownloadState.COMPLETED
    val spacing = C0reTheme.spacing
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.s, vertical = spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 72.dp)
                .then(
                    if (playable) {
                        Modifier
                            .c0reFocusIndication(shape = shape, focusedScale = 1f)
                            .clip(shape)
                            .clickable(onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .semantics(mergeDescendants = true) {}
                .padding(spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            ArtworkImage(
                url = download.posterUrl,
                contentDescription = null,
                modifier = Modifier
                    .width(56.dp)
                    .aspectRatio(POSTER_ASPECT_RATIO)
                    .clip(MaterialTheme.shapes.small),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(download.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${download.statusLabel()} · ${download.sizeLabel()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (download.state == DownloadState.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                when (download.state) {
                    DownloadState.DOWNLOADING, DownloadState.PAUSED -> ProgressStrip(progress = download.percent / 100f)
                    DownloadState.QUEUED, DownloadState.REMOVING -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    DownloadState.COMPLETED, DownloadState.FAILED -> Unit
                }
            }
            if (playable) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.vod_downloads_play),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        IconButton(
            onClick = onRemove,
            enabled = download.state != DownloadState.REMOVING,
            modifier = Modifier.c0reFocusIndication(shape = CircleShape),
        ) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.vod_delete))
        }
    }
}
