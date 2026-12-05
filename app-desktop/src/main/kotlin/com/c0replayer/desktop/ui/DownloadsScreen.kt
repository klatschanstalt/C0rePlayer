package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.model.DownloadState
import com.c0replayer.desktop.app.HlsFailure
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DownloadManager
import com.c0replayer.desktop.app.LiveRecorder
import java.io.File
import androidx.compose.foundation.layout.PaddingValues
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.ProgressStrip
import com.c0replayer.core.designsystem.component.SectionHeader
import com.c0replayer.core.designsystem.glass.GlassCard
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme

private fun sizeText(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.2f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.1f MB".format(bytes / (1L shl 20).toDouble())
    else -> "${bytes / 1024} KB"
}

@Composable
fun DownloadsScreen(
    graph: AppGraph,
    downloads: DownloadManager,
    recorder: LiveRecorder,
    texts: Texts,
    onPlayFile: (title: String, file: File) -> Unit,
) {
    val items by downloads.items.collectAsState()
    val recVersion by recorder.version.collectAsState()
    val active by recorder.active.collectAsState()
    // recVersion als Schluessel fuer Neuberechnung der Dateiliste
    val recordings = remember(recVersion, items) { recorder.list() }
    val used = remember(items, recordings) { downloads.usedBytes() + recorder.usedBytes() }

    LazyColumn(
        Modifier.fillMaxWidth().padding(C0reTheme.spacing.l),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        item { Text(texts.storageUsed(sizeText(used)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item { SectionHeader(title = texts.downloadsSection, modifier = Modifier.padding(horizontal = 0.dp)) }
        if (items.isEmpty()) item { EmptyState(title = texts.noDownloads, message = "", icon = C0reIcons.Download, modifier = Modifier.fillMaxWidth()) }
        items(items, key = { it.id }) { d ->
            GlassCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(C0reTheme.spacing.l)) {
                Text(d.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                val status = when {
                    d.failure == HlsFailure.LIVE -> texts.downloadLive
                    d.failure == HlsFailure.DRM -> texts.downloadDrm
                    d.failure == HlsFailure.DISK_FULL -> texts.downloadDiskFull
                    d.unsupported -> texts.downloadUnsupported
                    d.state == DownloadState.COMPLETED -> "${texts.downloaded} · ${sizeText(d.bytesDownloaded)}"
                    d.state == DownloadState.PAUSED -> "${texts.downloadPaused} · ${(d.progress * 100).toInt()} %"
                    d.state == DownloadState.FAILED -> texts.downloadFailed
                    d.state == DownloadState.QUEUED -> texts.downloadQueued
                    else -> "${(d.progress * 100).toInt()} % · ${sizeText(d.bytesDownloaded)}"
                }
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (d.state == DownloadState.DOWNLOADING || d.state == DownloadState.PAUSED) {
                    ProgressStrip(d.progress, Modifier.padding(top = C0reTheme.spacing.s))
                }
                Row(
                    Modifier.padding(top = C0reTheme.spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
                ) {
                    when (d.state) {
                        DownloadState.COMPLETED ->
                            GlassButton(onClick = { onPlayFile(d.title, downloads.fileOf(d)) }, leadingIcon = C0reIcons.Play) { Text(texts.playAction) }
                        DownloadState.DOWNLOADING, DownloadState.QUEUED ->
                            GlassButton(onClick = { downloads.pause(d.id) }, style = GlassButtonStyle.Secondary, leadingIcon = C0reIcons.Pause) { Text(texts.pauseAction) }
                        DownloadState.PAUSED, DownloadState.FAILED ->
                            if (!d.unsupported) GlassButton(onClick = { downloads.resume(d.id) }, style = GlassButtonStyle.Secondary, leadingIcon = C0reIcons.Refresh) { Text(texts.resumeAction) }
                        else -> {}
                    }
                    GlassButton(onClick = { downloads.remove(d.id) }, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Delete) { Text(texts.deleteAction) }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                SectionHeader(title = texts.recordingsSection, modifier = Modifier.weight(1f))
                GlassButton(onClick = { recorder.openFolder() }, style = GlassButtonStyle.Secondary) { Text(texts.openFolderAction) }
            }
        }
        if (recordings.isEmpty()) item { EmptyState(title = texts.noRecordings, message = "", icon = C0reIcons.Record, modifier = Modifier.fillMaxWidth()) }
        items(recordings, key = { it.absolutePath }) { f ->
            GlassCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(C0reTheme.spacing.l)) {
                Text(f.nameWithoutExtension, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(sizeText(f.length()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.padding(top = C0reTheme.spacing.s), horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                    GlassButton(onClick = { onPlayFile(f.nameWithoutExtension, f) }, leadingIcon = C0reIcons.Play) { Text(texts.playAction) }
                    GlassButton(onClick = { recorder.delete(f) }, style = GlassButtonStyle.Ghost, enabled = f != active, leadingIcon = C0reIcons.Delete) { Text(texts.deleteAction) }
                }
            }
        }
    }
}
