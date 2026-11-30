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
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoFile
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
import androidx.compose.ui.platform.LocalContext
import android.text.format.DateUtils
import android.text.format.Formatter
import com.c0replayer.core.player.recording.Recording
import com.c0replayer.core.player.recording.RecordingStatus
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
        onDeleteRecording = viewModel::deleteRecording,
        onStopRecording = viewModel::stopRecording,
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
    onDeleteRecording: (Recording) -> Unit = {},
    onStopRecording: (Recording) -> Unit = {},
) {
    var pendingRemoval by remember { mutableStateOf<OfflineDownload?>(null) }
    var pendingRecordingRemoval by remember { mutableStateOf<Recording?>(null) }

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
                state.isEmpty -> StateContainer {
                    EmptyState(
                        icon = Icons.Filled.DownloadForOffline,
                        title = stringResource(R.string.vod_downloads_empty_title),
                        message = stringResource(R.string.vod_downloads_empty_message),
                    )
                }
                else -> LazyColumn(contentPadding = PaddingValues(vertical = C0reTheme.spacing.s)) {
                    if (state.recordings.isNotEmpty()) {
                        item(key = "recordings-header") { SectionHeader(stringResource(R.string.vod_recordings)) }
                        items(state.recordings, key = { "rec-" + it.id }) { recording ->
                            RecordingRow(
                                recording = recording,
                                onPlay = { onPlay(Recording.playerKey(recording.id)) },
                                onStop = { onStopRecording(recording) },
                                onDelete = { pendingRecordingRemoval = recording },
                            )
                            HorizontalDivider()
                        }
                        if (state.downloads.isNotEmpty()) {
                            item(key = "downloads-header") { SectionHeader(stringResource(R.string.vod_downloads)) }
                        }
                    }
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

    pendingRecordingRemoval?.let { recording ->
        AlertDialog(
            onDismissRequest = { pendingRecordingRemoval = null },
            title = { Text(stringResource(R.string.vod_recording_delete_title)) },
            text = { Text(stringResource(R.string.vod_downloads_delete_message, recording.title)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteRecording(recording)
                    pendingRecordingRemoval = null
                }) { Text(stringResource(R.string.vod_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRecordingRemoval = null }) { Text(stringResource(R.string.vod_cancel)) }
            },
        )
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

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s),
    )
}

@Composable
private fun RecordingRow(recording: Recording, onPlay: () -> Unit, onStop: () -> Unit, onDelete: () -> Unit) {
    val spacing = C0reTheme.spacing
    val shape = MaterialTheme.shapes.medium
    val context = LocalContext.current
    val running = recording.status == RecordingStatus.RECORDING
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.s, vertical = spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 64.dp)
                .then(
                    if (recording.isPlayable) {
                        Modifier
                            .c0reFocusIndication(shape = shape, focusedScale = 1f)
                            .clip(shape)
                            .clickable(onClick = onPlay)
                    } else {
                        Modifier
                    },
                )
                .semantics(mergeDescendants = true) {}
                .padding(spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            Icon(
                if (running) Icons.Filled.FiberManualRecord else Icons.Filled.VideoFile,
                contentDescription = null,
                tint = if (running) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(recording.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val date = DateUtils.formatDateTime(context, recording.startedAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH)
                val size = Formatter.formatShortFileSize(context, recording.sizeBytes)
                Text(
                    "${recordingStatusLabel(recording.status)} · $date · $size",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (recording.status == RecordingStatus.FAILED || recording.status == RecordingStatus.PROTECTED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            if (recording.isPlayable) {
                Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.vod_downloads_play), tint = MaterialTheme.colorScheme.primary)
            }
        }
        if (running) {
            IconButton(onClick = onStop, modifier = Modifier.c0reFocusIndication(shape = CircleShape)) {
                Icon(Icons.Filled.Stop, contentDescription = stringResource(R.string.vod_recording_stop))
            }
        } else {
            IconButton(onClick = onDelete, modifier = Modifier.c0reFocusIndication(shape = CircleShape)) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.vod_delete))
            }
        }
    }
}

@Composable
private fun recordingStatusLabel(status: RecordingStatus): String = stringResource(
    when (status) {
        RecordingStatus.RECORDING -> R.string.vod_recording_running
        RecordingStatus.COMPLETED -> R.string.vod_recording_completed
        RecordingStatus.FAILED -> R.string.vod_recording_failed
        RecordingStatus.PROTECTED -> R.string.vod_recording_protected
    },
)
