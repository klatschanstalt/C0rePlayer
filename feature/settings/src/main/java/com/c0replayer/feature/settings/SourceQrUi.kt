package com.c0replayer.feature.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.c0replayer.core.data.transfer.SourceTransfer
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
 * „Per QR teilen“: Stufe 1 fragt ausdrücklich, ob Zugangsdaten eingeschlossen werden (Standard: nein);
 * Stufe 2 zeigt den QR-Code und – nur mit Zugangsdaten – den Einmal-Code zum Entschlüsseln.
 */
@Composable
internal fun SourceQrShareDialog(
    source: SourceConfig,
    onCreate: suspend (includeCredentials: Boolean) -> SettingsViewModel.QrShare?,
    onDismiss: () -> Unit,
) {
    var include by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var share by remember { mutableStateOf<SettingsViewModel.QrShare?>(null) }
    val scope = rememberCoroutineScope()
    val current = share
    if (current == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.settings_qr_share_title, source.name)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                    Text(stringResource(R.string.settings_qr_share_intro), style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                        Text(stringResource(R.string.settings_qr_include_credentials), Modifier.weight(1f))
                        Switch(checked = include, onCheckedChange = { include = it }, enabled = !busy)
                    }
                    Text(
                        stringResource(if (include) R.string.settings_qr_credentials_warning else R.string.settings_qr_no_credentials_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val result = onCreate(include)
                            busy = false
                            if (result == null) onDismiss() else share = result
                        }
                    },
                ) { Text(stringResource(R.string.settings_qr_create)) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
        )
    } else {
        val bitmap = remember(current.payload) { qrBitmap(current.payload) }
        AlertDialog(
            onDismissRequest = onDismiss,
            // FLAG_SECURE auf dem Dialog-Fenster: QR-Code/Einmal-Code erscheinen nicht in Screenshots/Aufnahmen.
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
            title = { Text(stringResource(R.string.settings_qr_share_title, source.name)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s), modifier = Modifier.fillMaxWidth()) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = stringResource(R.string.settings_qr_image_description),
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(260.dp).background(Color.White),
                        )
                    } else {
                        Text(stringResource(R.string.settings_qr_error))
                    }
                    current.code?.let { code ->
                        Text(stringResource(R.string.settings_qr_code_label), style = MaterialTheme.typography.labelLarge)
                        Text(SourceTransfer.formatCode(code), style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace)
                        Text(stringResource(R.string.settings_qr_code_hint), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_qr_done)) } },
        )
    }
}

/** Fragt den auf dem anderen Gerät angezeigten Einmal-Code für einen verschlüsselten QR ab. */
@Composable
internal fun SourceQrCodeDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_qr_code_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                Text(stringResource(R.string.settings_qr_code_dialog_message), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter { c -> c.isLetterOrDigit() || c == ' ' || c == '-' }.take(20) },
                    label = { Text(stringResource(R.string.settings_qr_code_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = SourceTransfer.normalizeCode(code).isNotEmpty(), onClick = { onConfirm(code) }) {
                Text(stringResource(R.string.settings_qr_import))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
    )
}
