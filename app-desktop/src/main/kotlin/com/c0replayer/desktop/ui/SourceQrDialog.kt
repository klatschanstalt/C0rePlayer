package com.c0replayer.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.c0replayer.core.data.transfer.SourceTransfer
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.desktop.app.AppGraph
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.awt.image.BufferedImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** QR-Inhalt einer Quelle; [code] ist nur bei eingeschlossenen Zugangsdaten gesetzt (Einmal-Code zur Anzeige). */
data class QrShare(val payload: String, val code: String?)

/** Rendert [text] als QR-Code (schwarz auf weiß mit Ruhezone); `null` bei Fehlern (z. B. zu lang). */
fun qrImage(text: String, size: Int = 512): ImageBitmap? = runCatching {
    val hints = mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
    val image = BufferedImage(matrix.width, matrix.height, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
        image.setRGB(x, y, if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
    }
    image.toComposeImageBitmap()
}.getOrNull()

/** Wie `SettingsViewModel.createQrShare` auf Android: Zugangsdaten nur auf ausdrücklichen Wunsch, dann mit Einmal-Code verschlüsselt. */
suspend fun createQrShare(graph: AppGraph, source: SourceConfig, includeCredentials: Boolean): QrShare? = runCatching {
    val creds = if (includeCredentials) graph.secureStorage.credentials(source.id) else null
    val full = graph.sourceSecrets.full(source)
    val code = if (includeCredentials) SourceTransfer.newCode() else null
    val payload = withContext(Dispatchers.Default) { SourceTransfer.encode(full, creds, includeCredentials, code?.toCharArray()) }
    QrShare(payload, code)
}.getOrNull()

/**
 * „Per QR teilen“: Stufe 1 fragt ausdrücklich, ob Zugangsdaten eingeschlossen werden (Standard: nein); Stufe 2
 * zeigt den QR-Code und – nur mit Zugangsdaten – den Einmal-Code zum Entschlüsseln.
 */
@Composable
fun SourceQrDialog(graph: AppGraph, source: SourceConfig, texts: Texts, onDismiss: () -> Unit) {
    val plainAllowed = remember(source) { SourceTransfer.isPlainShareAllowed(source) }
    var include by remember { mutableStateOf(!plainAllowed) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var share by remember { mutableStateOf<QrShare?>(null) }
    val scope = rememberCoroutineScope()
    val current = share
    if (current == null) {
        GlassDialog(
            onDismiss = onDismiss,
            title = "${texts.qrShare}: ${source.name}",
            text = texts.qrIntro,
            confirm = {
                GlassButton(enabled = !busy, onClick = {
                    busy = true
                    failed = false
                    scope.launch {
                        val result = createQrShare(graph, source, include)
                        busy = false
                        if (result == null) failed = true else share = result
                    }
                }) { Text(texts.qrCreate) }
            },
            dismiss = { GlassButton(onClick = onDismiss, style = GlassButtonStyle.Ghost) { Text(texts.cancel) } },
            modifier = Modifier.width(520.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = include, onCheckedChange = { include = it }, enabled = !busy && plainAllowed)
                    Text(texts.qrIncludeCredentials, Modifier.weight(1f))
                }
                if (!plainAllowed) Text(texts.qrPlainBlocked, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                if (failed) Text(texts.qrError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    } else {
        val bitmap = remember(current.payload) { qrImage(current.payload) }
        GlassDialog(
            onDismiss = onDismiss,
            title = "${texts.qrShare}: ${source.name}",
            confirm = { GlassButton(onClick = onDismiss) { Text(texts.qrDone) } },
            modifier = Modifier.width(520.dp),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                if (bitmap != null) {
                    // Weißer Hintergrund bleibt: funktional (Scanbarkeit).
                    Image(bitmap = bitmap, contentDescription = texts.qrShare, filterQuality = FilterQuality.None, modifier = Modifier.size(260.dp).background(Color.White))
                } else {
                    Text(texts.qrError)
                }
                current.code?.let { code ->
                    Text(texts.qrCodeLabel, style = MaterialTheme.typography.labelLarge)
                    Text(SourceTransfer.formatCode(code), style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace)
                    Text(texts.qrCodeHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
