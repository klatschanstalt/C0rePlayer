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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.c0replayer.core.common.R as CommonR

/**
 * Zeigt den beim letzten Lauf gespeicherten Absturz-/Fehlerbericht. Der Bericht ist bereits geschwärzt und wird
 * nirgendwohin gesendet – der Benutzer kann ihn kopieren oder über das System-Teilen-Menü weitergeben.
 */
@Composable
fun CrashReportDialog(report: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    // Der Berichtskopf stammt aus CrashReportFormatter und ist bewusst unübersetzt (siehe CrashReportFormatter).
    val fatal = report.lineSequence().firstOrNull()?.contains(FATAL_REPORT_MARKER) == true
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (fatal) CommonR.string.crash_dialog_title_fatal else CommonR.string.crash_dialog_title_error)) },
        text = {
            Column {
                Text(
                    stringResource(CommonR.string.crash_dialog_message),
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
            TextButton(onClick = { copy(context, report) }) { Text(stringResource(CommonR.string.crash_dialog_copy)) }
        },
        dismissButton = {
            Column {
                TextButton(onClick = { share(context, report) }) { Text(stringResource(CommonR.string.crash_dialog_share)) }
                TextButton(onClick = onDismiss) { Text(stringResource(CommonR.string.crash_dialog_discard)) }
            }
        },
    )
}

private fun copy(context: Context, report: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(CommonR.string.crash_dialog_clip_label), report))
    Toast.makeText(context, CommonR.string.crash_dialog_copied, Toast.LENGTH_SHORT).show()
}

private fun share(context: Context, report: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, context.getString(CommonR.string.crash_dialog_clip_label))
        putExtra(Intent.EXTRA_TEXT, report)
    }
    context.startActivity(Intent.createChooser(send, context.getString(CommonR.string.crash_dialog_share_title)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Kennzeichen fataler Berichte im (unübersetzten) Kopf von CrashReportFormatter. */
private const val FATAL_REPORT_MARKER = "Absturzbericht"
