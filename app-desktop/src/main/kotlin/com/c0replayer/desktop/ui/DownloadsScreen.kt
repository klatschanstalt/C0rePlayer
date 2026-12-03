package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.model.DownloadState
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DownloadManager
import com.c0replayer.desktop.app.LiveRecorder
import java.io.File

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

    LazyColumn(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text(texts.storageUsed(sizeText(used)), style = MaterialTheme.typography.labelLarge) }
        item { Text(texts.downloadsSection, style = MaterialTheme.typography.titleLarge) }
        if (items.isEmpty()) item { Text(texts.noDownloads) }
        items(items, key = { it.id }) { d ->
            Column(Modifier.fillMaxWidth()) {
                Text(d.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                val status = when {
                    d.unsupported -> texts.downloadUnsupported
                    d.state == DownloadState.COMPLETED -> "${texts.downloaded} · ${sizeText(d.bytesDownloaded)}"
                    d.state == DownloadState.PAUSED -> "${texts.downloadPaused} · ${(d.progress * 100).toInt()} %"
                    d.state == DownloadState.FAILED -> texts.downloadFailed
                    d.state == DownloadState.QUEUED -> texts.downloadQueued
                    else -> "${(d.progress * 100).toInt()} % · ${sizeText(d.bytesDownloaded)}"
                }
                Text(status, style = MaterialTheme.typography.bodySmall)
                if (d.state == DownloadState.DOWNLOADING || d.state == DownloadState.PAUSED) {
                    LinearProgressIndicator(progress = { d.progress }, modifier = Modifier.fillMaxWidth())
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when (d.state) {
                        DownloadState.COMPLETED ->
                            TextButton(onClick = { onPlayFile(d.title, downloads.fileOf(d)) }) { Text(texts.playAction) }
                        DownloadState.DOWNLOADING, DownloadState.QUEUED ->
                            TextButton(onClick = { downloads.pause(d.id) }) { Text(texts.pauseAction) }
                        DownloadState.PAUSED, DownloadState.FAILED ->
                            if (!d.unsupported) TextButton(onClick = { downloads.resume(d.id) }) { Text(texts.resumeAction) }
                        else -> {}
                    }
                    TextButton(onClick = { downloads.remove(d.id) }) { Text(texts.deleteAction) }
                }
                HorizontalDivider()
            }
        }
        item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(texts.recordingsSection, style = MaterialTheme.typography.titleLarge)
            OutlinedButton(onClick = { recorder.openFolder() }) { Text(texts.openFolderAction) }
        } }
        if (recordings.isEmpty()) item { Text(texts.noRecordings) }
        items(recordings, key = { it.absolutePath }) { f ->
            Column(Modifier.fillMaxWidth()) {
                Text(f.nameWithoutExtension, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sizeText(f.length()), style = MaterialTheme.typography.bodySmall)
                Row {
                    TextButton(onClick = { onPlayFile(f.nameWithoutExtension, f) }) { Text(texts.playAction) }
                    TextButton(onClick = { recorder.delete(f) }, enabled = f != active) { Text(texts.deleteAction) }
                }
                HorizontalDivider()
            }
        }
    }
}
