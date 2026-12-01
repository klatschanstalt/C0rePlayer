package com.c0replayer.feature.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.c0replayer.core.data.transfer.SourceTransfer
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.component.GlassSwitch
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.SourceConfig
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.launch

/** Rendert [text] als QR-Code (weiß/schwarz mit Ruhezone); null bei Fehlern (z. B. zu lang). */
internal fun qrBitmap(text: String, size: Int = 512): ImageBitmap? = runCatching {
    val hints = mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
    val w = matrix.width
    val h = matrix.height
    val pixels = IntArray(w * h) { i -> if (matrix[i % w, i / w]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}.getOrNull()

/**
 * "Per QR teilen": Stufe 1 fragt ausdruecklich, ob Zugangsdaten eingeschlossen werden (Standard: nein);
 * Stufe 2 zeigt den QR-Code und - nur mit Zugangsdaten - den Einmal-Code zum Entschluesseln.
 */
@Composable
internal fun SourceQrShareDialog(
    source: SourceConfig,
    onCreate: suspend (includeCredentials: Boolean) -> SettingsViewModel.QrShare?,
    onDismiss: () -> Unit,
) {
    val plainAllowed = remember(source) { SourceTransfer.isPlainShareAllowed(source) }
    var include by remember { mutableStateOf(!plainAllowed) }
    var busy by remember { mutableStateOf(false) }
    var share by remember { mutableStateOf<SettingsViewModel.QrShare?>(null) }
    val scope = rememberCoroutineScope()
    val current = share
    if (current == null) {
        GlassDialog(
            onDismiss = onDismiss,
            title = stringResource(R.string.settings_qr_share_title, source.name),
            text = stringResource(R.string.settings_qr_share_intro),
            confirm = {
                DialogConfirmButton(
                    text = stringResource(R.string.settings_qr_create),
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val result = onCreate(include)
                            busy = false
                            if (result == null) onDismiss() else share = result
                        }
                    },
                )
            },
            dismiss = { DialogDismissButton(onClick = onDismiss) },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                    Text(stringResource(R.string.settings_qr_include_credentials), Modifier.weight(1f))
                    GlassSwitch(checked = include, onCheckedChange = { include = it }, enabled = !busy && plainAllowed)
                }
                if (!plainAllowed) {
                    Text(
                        stringResource(R.string.settings_qr_plain_blocked),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text(
                    stringResource(if (include) R.string.settings_qr_credentials_warning else R.string.settings_qr_no_credentials_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else {
        val bitmap = remember(current.payload) { qrBitmap(current.payload) }
        GlassDialog(
            secure = true,
            onDismiss = onDismiss,
            title = stringResource(R.string.settings_qr_share_title, source.name),
            confirm = { DialogConfirmButton(stringResource(R.string.settings_qr_done), onDismiss) },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s), modifier = Modifier.fillMaxWidth()) {
                if (bitmap != null) {
                    // Weisser Hintergrund bleibt: funktional (Scanbarkeit).
                    Image(
                        bitmap = bitmap,
                        contentDescription = stringResource(R.string.settings_qr_image_description),
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(240.dp).background(Color.White),
                    )
                } else {
                    Text(stringResource(R.string.settings_qr_error))
                }
                current.code?.let { code ->
                    Text(stringResource(R.string.settings_qr_code_label), style = MaterialTheme.typography.labelLarge)
                    Text(SourceTransfer.formatCode(code), style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace)
                    Text(stringResource(R.string.settings_qr_code_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Fragt den auf dem anderen Geraet angezeigten Einmal-Code fuer einen verschluesselten QR ab. */
@Composable
internal fun SourceQrCodeDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    GlassDialog(
        secure = true,
        onDismiss = onDismiss,
        title = stringResource(R.string.settings_qr_code_dialog_title),
        text = stringResource(R.string.settings_qr_code_dialog_message),
        confirm = {
            DialogConfirmButton(
                text = stringResource(R.string.settings_qr_import),
                enabled = SourceTransfer.normalizeCode(code).isNotEmpty(),
                onClick = { onConfirm(code) },
            )
        },
        dismiss = { DialogDismissButton(onClick = onDismiss) },
    ) {
        GlassTextField(
            value = code,
            onValueChange = { code = it.filter { c -> c.isLetterOrDigit() || c == ' ' || c == '-' }.take(20) },
            label = stringResource(R.string.settings_qr_code_label),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
    }
}
