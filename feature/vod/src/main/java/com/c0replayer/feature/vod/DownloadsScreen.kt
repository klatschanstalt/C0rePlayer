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
import com.c0replayer.core.designsystem.layout.horizontalPadding
import com.c0replayer.core.designsystem.layout.verticalPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.widthIn
import com.c0replayer.core.designsystem.glass.GlassCard
import com.c0replayer.core.designsystem.glass.GlassThickness
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.ui.graphics.vector.ImageVector
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.component.GlassTopBar
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.tabularNumbers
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
            GlassTopBar(
                title = stringResource(R.string.vod_downloads),
                navigationIcon = {
                    GlassIconButton(icon = C0reIcons.Back, contentDescription = stringResource(R.string.vod_back), onClick = onBack)
                },
                actions = {
                    if (state.hasActive) {
                        GlassIconButton(icon = C0reIcons.Pause, contentDescription = stringResource(R.string.vod_downloads_pause_all), onClick = onPauseAll)
                    }
                    if (state.hasPaused) {
                        GlassIconButton(icon = C0reIcons.Play, contentDescription = stringResource(R.string.vod_downloads_resume_all), onClick = onResumeAll)
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().horizontalPadding(padding)) {
            when {
                state.isLoading -> LoadingIndicator(
                    label = stringResource(R.string.vod_downloads_loading),
                    modifier = Modifier.align(Alignment.Center).verticalPadding(padding),
                )
                state.isEmpty -> StateContainer(Modifier.verticalPadding(padding)) {
                    EmptyState(
                        icon = Icons.Filled.DownloadForOffline,
                        title = stringResource(R.string.vod_downloads_empty_title),
                        message = stringResource(R.string.vod_downloads_empty_message),
                    )
                }
                else -> LazyColumn(
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().align(Alignment.TopCenter),
                    contentPadding = PaddingValues(
                        top = padding.calculateTopPadding() + C0reTheme.spacing.s,
                        bottom = padding.calculateBottomPadding() + C0reTheme.spacing.s,
                    ),
                ) {
                    if (state.recordings.isNotEmpty()) {
                        item(key = "recordings-header") { SectionHeader(stringResource(R.string.vod_recordings)) }
                        items(state.recordings, key = { "rec-" + it.id }, contentType = { "DownloadsScreen-recordings" }) { recording ->
                            RecordingRow(
                                recording = recording,
                                onPlay = { onPlay(Recording.playerKey(recording.id)) },
                                onStop = { onStopRecording(recording) },
                                onDelete = { pendingRecordingRemoval = recording },
                            )
                        }
                        if (state.downloads.isNotEmpty()) {
                            item(key = "downloads-header") { SectionHeader(stringResource(R.string.vod_downloads)) }
                        }
                    }
                    items(state.downloads, key = { it.id }, contentType = { "DownloadsScreen-downloads" }) { download ->
                        DownloadRow(
                            download = download,
                            onClick = { onPlay(download.contentKey) },
                            onRemove = { pendingRemoval = download },
                        )
                    }
                }
            }
        }
    }

    pendingRecordingRemoval?.let { recording ->
        GlassDialog(
            onDismiss = { pendingRecordingRemoval = null },
            title = stringResource(R.string.vod_recording_delete_title),
            text = stringResource(R.string.vod_downloads_delete_message, recording.title),
            dismiss = {
                GlassButton(onClick = { pendingRecordingRemoval = null }, style = GlassButtonStyle.Ghost) { Text(stringResource(R.string.vod_cancel)) }
            },
            confirm = {
                GlassButton(onClick = {
                    onDeleteRecording(recording)
                    pendingRecordingRemoval = null
                }) { Text(stringResource(R.string.vod_delete)) }
            },
        )
    }

    pendingRemoval?.let { download ->
        GlassDialog(
            onDismiss = { pendingRemoval = null },
            title = stringResource(R.string.vod_downloads_delete_title),
            text = stringResource(R.string.vod_downloads_delete_message, download.title),
            dismiss = {
                GlassButton(onClick = { pendingRemoval = null }, style = GlassButtonStyle.Ghost) { Text(stringResource(R.string.vod_cancel)) }
            },
            confirm = {
                GlassButton(onClick = {
                    onRemove(download)
                    pendingRemoval = null
                }) { Text(stringResource(R.string.vod_delete)) }
            },
        )
    }
}

@Composable
private fun DownloadRow(download: OfflineDownload, onClick: () -> Unit, onRemove: () -> Unit) {
    val playable = download.state == DownloadState.COMPLETED
    val spacing = C0reTheme.spacing
    val shape = MaterialTheme.shapes.medium
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.l, vertical = spacing.xxs),
        thickness = GlassThickness.Thin,
        contentPadding = PaddingValues(0.dp),
    ) {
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Icon(
                            imageVector = downloadStatusIcon(download.state),
                            contentDescription = null,
                            tint = if (download.state == DownloadState.FAILED) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${download.statusLabel()} · ${download.sizeLabel()}",
                            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    when (download.state) {
                        DownloadState.DOWNLOADING, DownloadState.PAUSED -> ProgressStrip(progress = download.percent / 100f)
                        DownloadState.QUEUED, DownloadState.REMOVING -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        DownloadState.COMPLETED, DownloadState.FAILED -> Unit
                    }
                }
                if (playable) {
                    PlayLabel()
                }
            }
            GlassIconButton(
                icon = C0reIcons.Delete,
                contentDescription = stringResource(R.string.vod_delete),
                onClick = onRemove,
                tint = MaterialTheme.colorScheme.onSurface,
                enabled = download.state != DownloadState.REMOVING,
            )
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
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.l, vertical = spacing.xxs),
        thickness = GlassThickness.Thin,
        contentPadding = PaddingValues(0.dp),
    ) {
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
                    tint = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(recording.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val date = DateUtils.formatDateTime(context, recording.startedAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH)
                    val size = Formatter.formatShortFileSize(context, recording.sizeBytes)
                    Text(
                        "${recordingStatusLabel(recording.status)} · $date · $size",
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (recording.isPlayable) {
                        PlayLabel()
                }
            }
            if (running) {
                GlassIconButton(icon = Icons.Filled.Stop, contentDescription = stringResource(R.string.vod_recording_stop), onClick = onStop)
            } else {
                GlassIconButton(icon = C0reIcons.Delete, contentDescription = stringResource(R.string.vod_delete), onClick = onDelete, tint = MaterialTheme.colorScheme.onSurface)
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

private fun downloadStatusIcon(state: DownloadState): ImageVector = when (state) {
    DownloadState.COMPLETED -> Icons.Filled.DownloadDone
    DownloadState.FAILED -> C0reIcons.Warning
    DownloadState.PAUSED -> C0reIcons.Pause
    DownloadState.QUEUED, DownloadState.DOWNLOADING, DownloadState.REMOVING -> C0reIcons.Download
}

@Composable
private fun PlayLabel() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
        Icon(C0reIcons.Play, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(
            text = stringResource(R.string.vod_downloads_play),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}
