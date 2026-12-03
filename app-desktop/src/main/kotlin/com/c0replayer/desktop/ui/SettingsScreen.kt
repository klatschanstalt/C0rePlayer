package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.ui.settings.BackupSection
import com.c0replayer.desktop.ui.settings.ParentalSection
import com.c0replayer.desktop.ui.settings.ProfilesSection
import java.awt.Desktop
import java.net.URI

const val PRIVACY_URL = "https://c0re.pw/privacy/"

@Composable
fun SettingsScreen(graph: AppGraph, texts: Texts, dataDir: File, renderMode: RenderMode, onRenderMode: (RenderMode) -> Unit, version: String) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(texts.navSettings, style = MaterialTheme.typography.headlineSmall)
        Text(texts.renderMode, style = MaterialTheme.typography.titleMedium)
        listOf(RenderMode.Native to texts.renderNative, RenderMode.Software to texts.renderSoftware).forEach { (mode, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = renderMode == mode, onClick = { onRenderMode(mode) })
                Text(label)
            }
        }
        Text(texts.renderHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider()
        ProfilesSection(graph, texts)
        HorizontalDivider()
        ParentalSection(graph, texts)
        HorizontalDivider()
        BackupSection(graph, texts)
        HorizontalDivider()
        Text(texts.dataFolder, style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(dataDir.absolutePath, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f, fill = false))
            TextButton(onClick = { runCatching { Desktop.getDesktop().open(dataDir) } }) { Text("↗") }
        }
        HorizontalDivider()
        Text(texts.about, style = MaterialTheme.typography.titleMedium)
        Text("C0rePlayer $version")
        Text(texts.aboutText, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { runCatching { Desktop.getDesktop().browse(URI(PRIVACY_URL)) } }) { Text("${texts.privacy} ↗") }
    }
}
