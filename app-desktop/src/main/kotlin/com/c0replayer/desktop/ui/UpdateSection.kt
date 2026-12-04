package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.c0replayer.desktop.app.DesktopUpdater
import com.c0replayer.desktop.app.PackageKind
import com.c0replayer.desktop.app.UpdateState

/** Einstellungsbereich fuer Updates. */
@Composable
fun UpdateSection(updater: DesktopUpdater, texts: Texts) {
    val state by updater.state.collectAsState()
    val auto by updater.autoCheck.collectAsState()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(texts.updTitle, style = MaterialTheme.typography.titleMedium)
        Text("${texts.updCurrent}: ${updater.currentVersion}")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(checked = auto, onCheckedChange = { updater.setAutoCheck(it) })
            Text(texts.updAuto)
        }
        OutlinedButton(onClick = { updater.check() }, enabled = state !is UpdateState.Checking) {
            Text(texts.updCheck)
        }
        when (val s = state) {
            UpdateState.Idle -> Unit
            UpdateState.Checking -> Text(texts.updChecking)
            UpdateState.UpToDate -> Text(texts.updUpToDate)
            is UpdateState.Available -> {
                Text("${texts.updAvailable}: ${s.release.version}", style = MaterialTheme.typography.titleSmall)
                if (s.release.notes.isNotBlank()) {
                    Text(texts.updNotes, style = MaterialTheme.typography.labelLarge)
                    Text(s.release.notes.trim().take(NOTES_MAX).let { if (s.release.notes.trim().length > NOTES_MAX) "$it …" else it },
                        style = MaterialTheme.typography.bodySmall)
                }
                val direct = updater.packageKind.assetName != null
                Button(onClick = { updater.downloadAndInstall() }) {
                    Text(if (direct) texts.updInstall else texts.updOpenPage)
                }
            }
            is UpdateState.Downloading -> {
                Text("${texts.updDownloading} ${(s.progress * 100).toInt()} %")
                LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
            }
            is UpdateState.ReadyToInstall, UpdateState.Installing -> Text(texts.updInstalling)
            UpdateState.Installed -> {
                Text(texts.updInstalled)
                Button(onClick = { updater.restart() }) { Text(texts.updRestart) }
            }
            is UpdateState.ManualCommand -> {
                Text(texts.updManual)
                androidx.compose.foundation.text.selection.SelectionContainer { Text(s.command) }
            }
            is UpdateState.Error -> Text("${texts.updError}: ${s.message}", color = MaterialTheme.colorScheme.error)
        }
        if (updater.signedRepo) Text(texts.updRepoHint, style = MaterialTheme.typography.bodySmall)
        if (updater.packageKind.assetName == null) {
            Text(texts.updPortableHint, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

private const val NOTES_MAX = 600
