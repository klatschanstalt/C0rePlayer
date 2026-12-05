package com.c0replayer.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.c0replayer.desktop.app.DesktopCast
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme

/** Cast-Schaltfläche mit Geräteauswahl. [onCastStarted] kommt, wenn die Übertragung läuft (z. B. lokal pausieren). */
@Composable
fun CastButton(cast: DesktopCast, request: PlaybackRequest, texts: Texts, onCastStarted: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val state by cast.state.collectAsState()
    GlassButton(
        onClick = { open = true },
        style = if (state.connected != null) GlassButtonStyle.Primary else GlassButtonStyle.Secondary,
        leadingIcon = C0reIcons.Cast,
    ) { Text(texts.castButton) }
    if (!open) return
    DisposableEffect(Unit) {
        cast.startDiscovery()
        onDispose { cast.stopDiscovery() }
    }
    GlassDialog(
        onDismiss = { open = false },
        title = texts.castTitle,
        confirm = { GlassButton(onClick = { cast.startDiscovery() }, leadingIcon = C0reIcons.Refresh) { Text(texts.castRescan) } },
        dismiss = { GlassButton(onClick = { open = false }, style = GlassButtonStyle.Ghost) { Text(texts.close) } },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            state.connected?.let { c ->
                Text("${texts.castConnectedTo}: ${c.name}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
                    GlassIconButton(
                        icon = if (state.playing) C0reIcons.Pause else C0reIcons.Play,
                        contentDescription = null,
                        onClick = { if (state.playing) cast.pause() else cast.resume() },
                    )
                    GlassButton(onClick = { cast.setVolume(state.volume - 0.1f) }, style = GlassButtonStyle.Secondary) { Text("−") }
                    GlassButton(onClick = { cast.setVolume(state.volume + 0.1f) }, style = GlassButtonStyle.Secondary) { Text("+") }
                    GlassButton(onClick = { cast.stop() }, style = GlassButtonStyle.Ghost) { Text(texts.castStop) }
                }
            }
            if (state.devices.isEmpty()) {
                Text(
                    if (state.scanning) texts.castSearching else texts.castNoDevices,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.devices.forEach { d ->
                Text(
                    d.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                        .c0reFocusIndication(shape = MaterialTheme.shapes.small, borderWidth = 2.dp, focusedScale = 1f)
                        .clickable {
                            cast.play(d.id, request, onCastStarted)
                            open = false
                        }
                        .padding(vertical = C0reTheme.spacing.s),
                )
            }
            state.error?.let {
                val message = when (it) {
                    DesktopCast.ERROR_RELAY_NO_LAN -> texts.castRelayNoLan
                    DesktopCast.ERROR_RELAY_FIREWALL -> texts.castRelayFirewall
                    else -> it
                }
                Text("${texts.castFailed}: $message", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            Text(texts.castReachableHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
