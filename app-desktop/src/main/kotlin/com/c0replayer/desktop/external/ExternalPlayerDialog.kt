package com.c0replayer.desktop.external

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.component.GlassToggleRow
import com.c0replayer.desktop.ui.Texts
import com.c0replayer.desktop.ui.extConsentCredentials
import com.c0replayer.desktop.ui.extConsentDontAsk
import com.c0replayer.desktop.ui.extConsentOpen
import com.c0replayer.desktop.ui.extConsentText
import com.c0replayer.desktop.ui.extConsentTitle
import com.c0replayer.desktop.ui.extCancel

/**
 * Einwilligungsdialog vor der Übergabe an einen externen Player. Die URL selbst wird nicht angezeigt.
 * [onConfirm] erhält, ob "Für diese Sitzung nicht mehr fragen" gesetzt wurde.
 */
@Composable
fun ExternalPlayerConsentDialog(
    texts: Texts,
    player: ExternalPlayer,
    url: String,
    credentialsWarning: Boolean,
    onConfirm: (dontAskAgainThisSession: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var dontAsk by remember { mutableStateOf(false) }
    GlassDialog(
        onDismiss = onDismiss,
        title = texts.extConsentTitle(player.name),
        text = texts.extConsentText,
        confirm = { GlassButton(onClick = { onConfirm(dontAsk && !credentialsWarning) }) { Text(texts.extConsentOpen) } },
        dismiss = { GlassButton(onClick = onDismiss, style = GlassButtonStyle.Ghost) { Text(texts.extCancel) } },
    ) {
        if (credentialsWarning) {
            Text(texts.extConsentCredentials, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        } else {
            GlassToggleRow(texts.extConsentDontAsk, dontAsk, { dontAsk = it })
        }
    }
}
