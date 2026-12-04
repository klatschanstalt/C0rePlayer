package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.c0replayer.desktop.app.DesktopUpdater
import com.c0replayer.desktop.app.UpdateState

/** Dezente Leiste oben, solange ein Update verfuegbar und nicht geschlossen ist. */
@Composable
fun UpdateBanner(updater: DesktopUpdater, texts: Texts, onOpenSettings: () -> Unit) {
    val state by updater.state.collectAsState()
    val dismissed by updater.bannerDismissed.collectAsState()
    val available = state as? UpdateState.Available ?: return
    if (dismissed) return
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${texts.updAvailable}: ${available.release.version}", modifier = Modifier.weight(1f))
            TextButton(onClick = { updater.dismissBanner() }) { Text(texts.updLater) }
            OutlinedButton(onClick = onOpenSettings) { Text(texts.updUpdateNow) }
        }
    }
}
