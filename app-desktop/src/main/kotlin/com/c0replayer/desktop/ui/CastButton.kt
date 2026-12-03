package com.c0replayer.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.c0replayer.desktop.app.DesktopCast

/** Cast-Schaltfläche mit Geräteauswahl. [onCastStarted] kommt, wenn die Übertragung läuft (z. B. lokal pausieren). */
@Composable
fun CastButton(cast: DesktopCast, request: PlaybackRequest, texts: Texts, onCastStarted: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val state by cast.state.collectAsState()
    TextButton(onClick = { open = true }) {
        Text(texts.castButton, color = if (state.connected != null) MaterialTheme.colorScheme.primary else Color(0xFFE8F2FF))
    }
    if (!open) return
    DisposableEffect(Unit) {
        cast.startDiscovery()
        onDispose { cast.stopDiscovery() }
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(texts.castTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.connected?.let { c ->
                    Text("${texts.castConnectedTo}: ${c.name}", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { if (state.playing) cast.pause() else cast.resume() }) {
                            Text(if (state.playing) "❚❚" else "▶")
                        }
                        TextButton(onClick = { cast.setVolume(state.volume - 0.1f) }) { Text("🔉") }
                        TextButton(onClick = { cast.setVolume(state.volume + 0.1f) }) { Text("🔊") }
                        TextButton(onClick = { cast.stop() }) { Text(texts.castStop) }
                    }
                }
                if (state.devices.isEmpty()) {
                    Text(if (state.scanning) texts.castSearching else texts.castNoDevices)
                }
                state.devices.forEach { d ->
                    Text(
                        d.name,
                        modifier = Modifier.fillMaxWidth().clickable {
                            cast.play(d.id, request, onCastStarted)
                            open = false
                        }.padding(vertical = 8.dp),
                    )
                }
                state.error?.let {
                    Text("${texts.castFailed}: $it", color = MaterialTheme.colorScheme.error)
                }
                Text(texts.castReachableHint, style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = { TextButton(onClick = { cast.startDiscovery() }) { Text(texts.castRescan) } },
        dismissButton = { TextButton(onClick = { open = false }) { Text(texts.close) } },
    )
}
