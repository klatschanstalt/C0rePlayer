package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.c0replayer.core.model.DownloadState
import com.c0replayer.desktop.app.DownloadManager
import com.c0replayer.desktop.app.LiveRecorder
import com.c0replayer.desktop.mpv.MpvPlayer
import kotlinx.coroutines.delay
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.icons.C0reIcons

/** Status-/Start-Button fuer Download eines Films/einer Episode. */
@Composable
fun DownloadButton(downloads: DownloadManager, contentKey: String, texts: Texts, onStart: () -> Unit) {
    val items by downloads.items.collectAsState()
    val item = items.firstOrNull { it.contentKey == contentKey }
    when {
        item == null || item.state == DownloadState.FAILED && !item.unsupported ->
            GlassButton(onClick = onStart, style = GlassButtonStyle.Secondary, leadingIcon = C0reIcons.Download) { Text(texts.downloadAction) }
        item.state == DownloadState.COMPLETED -> GlassButton(onClick = {}, enabled = false, style = GlassButtonStyle.Secondary, leadingIcon = C0reIcons.Check) { Text(texts.downloaded) }
        item.unsupported -> GlassButton(onClick = {}, enabled = false, style = GlassButtonStyle.Secondary) { Text(texts.downloadUnsupported) }
        item.state == DownloadState.PAUSED ->
            GlassButton(onClick = { downloads.resume(item.id) }, style = GlassButtonStyle.Secondary) {
                Text("${texts.resumeAction} (${(item.progress * 100).toInt()} %)")
            }
        else -> GlassButton(onClick = { downloads.pause(item.id) }, style = GlassButtonStyle.Secondary) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text("${(item.progress * 100).toInt()} %")
        }
    }
}

/** Aufnahme-Button mit roter Anzeige und laufender Dauer. */
@Composable
fun RecordButton(recorder: LiveRecorder, player: MpvPlayer, channelName: String, texts: Texts) {
    val active by recorder.active.collectAsState()
    val startedAt by recorder.startedAt.collectAsState()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) {
        while (active != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    if (active == null) {
        GlassButton(onClick = { recorder.start(player, channelName) }, style = GlassButtonStyle.Secondary, leadingIcon = C0reIcons.Record) { Text(texts.recordAction) }
    } else {
        val s = ((now - startedAt) / 1000).coerceAtLeast(0)
        val time = "%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
        GlassButton(onClick = { recorder.stop(player) }, leadingIcon = C0reIcons.Record) {
            Text(texts.recordStop)
            Text("  $time", style = MaterialTheme.typography.labelMedium)
        }
    }
}
