package com.c0replayer.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.c0replayer.core.data.trakt.TraktLoginState
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.desktop.ui.stMsgTraktConnected
import com.c0replayer.desktop.ui.stTraktConnect
import com.c0replayer.desktop.ui.stTraktCopyCode
import com.c0replayer.desktop.ui.stTraktDisconnect
import com.c0replayer.desktop.ui.stTraktOpenBrowser
import com.c0replayer.desktop.ui.stTraktOpenUrl
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.net.URI
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Trakt-Geraete-Code-Anmeldung wie auf Android: Code + URL anzeigen, Polling bis verbunden, Trennen. */
@Composable
internal fun TraktLogin(e: SettingsEnv, configured: Boolean, connected: Boolean) {
    val t = e.texts
    var state by remember { mutableStateOf<TraktLoginState>(TraktLoginState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    fun cancelLogin() {
        job?.cancel()
        job = null
        state = TraktLoginState.Idle
    }

    Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
        when (val s = state) {
            is TraktLoginState.AwaitingUser -> {
                Text(t.stTraktOpenUrl(s.verificationUrl), style = MaterialTheme.typography.bodyMedium)
                Text(s.userCode, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                    GlassButton(onClick = { runCatching { Desktop.getDesktop().browse(URI(s.verificationUrl)) } }) { Text(t.stTraktOpenBrowser) }
                    GlassButton(
                        onClick = { runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(s.userCode), null) } },
                        style = GlassButtonStyle.Secondary,
                    ) { Text(t.stTraktCopyCode) }
                    GlassButton(onClick = ::cancelLogin, style = GlassButtonStyle.Ghost) { Text(t.cancel) }
                }
            }
            is TraktLoginState.Failed -> Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            else -> Unit
        }
        if (connected) {
            GlassButton(onClick = { e.scope.launch { e.graph.trakt.disconnect() } }, style = GlassButtonStyle.Secondary, modifier = Modifier) {
                Text(t.stTraktDisconnect)
            }
        } else if (state !is TraktLoginState.AwaitingUser) {
            GlassButton(
                enabled = configured,
                onClick = {
                    job?.cancel()
                    job = e.scope.launch {
                        e.graph.trakt.login().collect {
                            state = it
                            if (it is TraktLoginState.Connected) {
                                e.message(t.stMsgTraktConnected)
                                state = TraktLoginState.Idle
                            }
                        }
                    }
                },
            ) { Text(t.stTraktConnect) }
        }
    }
}
