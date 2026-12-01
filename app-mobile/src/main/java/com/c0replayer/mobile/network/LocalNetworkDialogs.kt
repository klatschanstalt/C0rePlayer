package com.c0replayer.mobile.network

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.c0replayer.core.common.R as CommonR
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassDialog

/** Erklaer- und Hinweisdialog zur Local-Network-Berechtigung (Info-Stil, keine Fehlerfarbe). */
@Composable
fun LocalNetworkDialogs(controller: LocalNetworkPermissionController) {
    val prompt by controller.prompt.collectAsStateWithLifecycle()
    when (prompt) {
        LocalNetworkPrompt.EXPLAIN -> GlassDialog(
            onDismiss = controller::onExplainDismissed,
            title = stringResource(CommonR.string.local_network_title),
            text = stringResource(CommonR.string.local_network_explain),
            dismiss = {
                GlassButton(onClick = controller::onExplainDismissed, style = GlassButtonStyle.Ghost) {
                    Text(stringResource(CommonR.string.local_network_not_now))
                }
            },
            confirm = {
                GlassButton(onClick = controller::onExplainConfirmed) { Text(stringResource(CommonR.string.local_network_continue)) }
            },
        )
        LocalNetworkPrompt.DENIED -> GlassDialog(
            onDismiss = controller::dismissDenied,
            title = stringResource(CommonR.string.local_network_denied_title),
            text = stringResource(CommonR.string.local_network_denied_text),
            dismiss = {
                GlassButton(onClick = controller::dismissDenied, style = GlassButtonStyle.Ghost) {
                    Text(stringResource(CommonR.string.local_network_close))
                }
            },
            confirm = {
                GlassButton(onClick = { controller.dismissDenied(); controller.openAppSettings() }) {
                    Text(stringResource(CommonR.string.local_network_open_settings))
                }
            },
        )
        null -> Unit
    }
}
