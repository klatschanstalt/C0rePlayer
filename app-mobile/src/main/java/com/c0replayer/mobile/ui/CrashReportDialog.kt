package com.c0replayer.mobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Zeigt den beim letzten Lauf gespeicherten Absturz-/Fehlerbericht. Der Bericht ist bereits geschwärzt und wird
 * nirgendwohin gesendet – der Benutzer kann ihn kopieren oder über das System-Teilen-Menü weitergeben.
 */
@Composable
fun CrashReportDialog(report: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val fatal = report.lineSequence().firstOrNull()?.contains("Absturzbericht") == true
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (fatal) "C0rePlayer wurde unerwartet beendet" else "Wiedergabefehler protokolliert") },
        text = {
            Column {
                Text(
                    "Der folgende Bericht enthält keine Passwörter oder Zugangsdaten. Kopiere ihn, um den Fehler zu melden.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(12.dp))
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = MaterialTheme.shapes.small) {
                    SelectionContainer {
                        Text(
                            report,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState()),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { copy(context, report) }) { Text("Kopieren") }
        },
        dismissButton = {
            Column {
                TextButton(onClick = { share(context, report) }) { Text("Teilen") }
                TextButton(onClick = onDismiss) { Text("Verwerfen") }
            }
        },
    )
}

private fun copy(context: Context, report: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("C0rePlayer Absturzbericht", report))
    Toast.makeText(context, "Bericht kopiert", Toast.LENGTH_SHORT).show()
}

private fun share(context: Context, report: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "C0rePlayer Absturzbericht")
        putExtra(Intent.EXTRA_TEXT, report)
    }
    context.startActivity(Intent.createChooser(send, "Bericht teilen").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
