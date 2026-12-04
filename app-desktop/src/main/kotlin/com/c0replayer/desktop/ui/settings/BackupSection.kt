package com.c0replayer.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.c0replayer.core.data.backup.BackupException
import com.c0replayer.core.data.backup.BackupPayload
import com.c0replayer.core.data.backup.BackupSummary
import com.c0replayer.core.data.backup.RestoreOutcome
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DesktopBackup
import com.c0replayer.desktop.ui.Texts
import com.c0replayer.desktop.ui.backupExport
import com.c0replayer.desktop.ui.backupExportDialog
import com.c0replayer.desktop.ui.backupExported
import com.c0replayer.desktop.ui.backupFailed
import com.c0replayer.desktop.ui.backupHint
import com.c0replayer.desktop.ui.backupImport
import com.c0replayer.desktop.ui.backupImportDialog
import com.c0replayer.desktop.ui.backupImported
import com.c0replayer.desktop.ui.backupInvalid
import com.c0replayer.desktop.ui.backupPassword
import com.c0replayer.desktop.ui.backupPasswordMismatch
import com.c0replayer.desktop.ui.backupPasswordRepeat
import com.c0replayer.desktop.ui.backupPasswordShort
import com.c0replayer.desktop.ui.backupReplace
import com.c0replayer.desktop.ui.backupExtras
import com.c0replayer.desktop.ui.backupReplaceText
import com.c0replayer.desktop.ui.backupReplaceTitle
import com.c0replayer.desktop.ui.backupRestoreFailed
import com.c0replayer.desktop.ui.backupRestoreFailedRolledBack
import com.c0replayer.desktop.ui.backupTitle
import com.c0replayer.desktop.ui.backupUnsupported
import com.c0replayer.desktop.ui.backupWorking
import com.c0replayer.desktop.ui.backupWrongPassword
import com.c0replayer.desktop.ui.cancel
import com.c0replayer.desktop.ui.pinCurrent
import com.c0replayer.desktop.ui.pinLockedUntil
import com.c0replayer.desktop.ui.pinWrong
import com.c0replayer.desktop.ui.confirm
import java.awt.FileDialog
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val BACKUP_PASSWORD_MIN_LENGTH = 8
private const val BACKUP_FILE_NAME = "c0replayer-backup.c0rb"

private fun Texts.describe(e: Throwable): String = when (e) {
    is BackupException.WrongPasswordOrCorrupt -> backupWrongPassword
    is BackupException.InvalidFormat -> backupInvalid
    is BackupException.UnsupportedVersion -> backupUnsupported
    else -> backupFailed
}

/** Dateidialog (blockierend, daher nicht auf dem UI-Thread). Liefert `null` bei Abbruch. */
private suspend fun chooseFile(title: String, save: Boolean): File? = withContext(Dispatchers.IO) {
    val dialog = FileDialog(null as java.awt.Frame?, title, if (save) FileDialog.SAVE else FileDialog.LOAD)
    if (save) dialog.file = BACKUP_FILE_NAME
    dialog.isVisible = true
    val name = dialog.file
    val dir = dialog.directory
    dialog.dispose()
    if (name == null || dir == null) null else File(dir, name)
}

@Composable
private fun PasswordDialog(texts: Texts, title: String, repeat: Boolean, onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = password, onValueChange = { password = it }, label = { Text(texts.backupPassword) },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                )
                if (repeat) {
                    OutlinedTextField(
                        value = again, onValueChange = { again = it }, label = { Text(texts.backupPasswordRepeat) },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = password.isNotEmpty(), onClick = {
                when {
                    repeat && password.length < BACKUP_PASSWORD_MIN_LENGTH -> error = texts.backupPasswordShort
                    repeat && password != again -> error = texts.backupPasswordMismatch
                    else -> onConfirm(password.toCharArray())
                }
            }) { Text(texts.confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(texts.cancel) } },
    )
}

private class PendingImport(val bytes: ByteArray, val payload: BackupPayload? = null, val summary: BackupSummary? = null)

@Composable
fun BackupSection(graph: AppGraph, texts: Texts) {
    val manager = remember(graph) { DesktopBackup.create(graph) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var exportDialog by remember { mutableStateOf(false) }
    var importFile by remember { mutableStateOf<ByteArray?>(null) }
    var pending by remember { mutableStateOf<PendingImport?>(null) }

    fun report(text: String, error: Boolean) {
        message = text
        isError = error
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(texts.backupTitle, style = MaterialTheme.typography.titleMedium)
        Text(texts.backupHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(enabled = !busy, onClick = { message = null; exportDialog = true }) { Text(texts.backupExport) }
            TextButton(enabled = !busy, onClick = {
                message = null
                scope.launch {
                    val file = chooseFile(texts.backupImportDialog, save = false) ?: return@launch
                    runCatching { withContext(Dispatchers.IO) { file.readBytes() } }
                        .onSuccess { importFile = it }
                        .onFailure { report(texts.backupFailed, true) }
                }
            }) { Text(texts.backupImport) }
        }
        if (busy) Text(texts.backupWorking, style = MaterialTheme.typography.bodySmall)
        message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        }
    }

    if (exportDialog) {
        PasswordDialog(texts, texts.backupExport, repeat = true, onDismiss = { exportDialog = false }) { password ->
            exportDialog = false
            scope.launch {
                val target = chooseFile(texts.backupExportDialog, save = true) ?: return@launch
                busy = true
                try {
                    val bytes = manager.export(password)
                    withContext(Dispatchers.IO) { target.writeBytes(bytes) }
                    report(texts.backupExported, false)
                } catch (e: Exception) {
                    report(texts.describe(e), true)
                } finally {
                    password.fill('\u0000')
                    busy = false
                }
            }
        }
    }

    importFile?.let { bytes ->
        PasswordDialog(texts, texts.backupImport, repeat = false, onDismiss = { importFile = null }) { password ->
            importFile = null
            scope.launch {
                busy = true
                try {
                    val payload = manager.decode(bytes, password)
                    pending = PendingImport(bytes, payload, manager.summarize(payload))
                } catch (e: Exception) {
                    report(texts.describe(e), true)
                } finally {
                    password.fill('\u0000')
                    busy = false
                }
            }
        }
    }

    pending?.let { p ->
        val payload = p.payload
        val summary = p.summary
        if (payload != null && summary != null) {
            val pinSet by graph.parentalControl.isPinSet.collectAsState(false)
            var pin by remember(p) { mutableStateOf("") }
            var pinError by remember(p) { mutableStateOf<String?>(null) }
            AlertDialog(
                onDismissRequest = { pending = null },
                title = { Text(texts.backupReplaceTitle) },
                text = {
                    val (extrasDe, extrasEn) = backupExtras(summary.progress, summary.hasParentalPin, summary.hasOpenSubtitles, summary.hasTrakt)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(texts.backupReplaceText(summary.sources, summary.profiles, summary.categories, summary.favorites, extrasDe, extrasEn))
                        if (pinSet) {
                            OutlinedTextField(
                                value = pin, onValueChange = { pin = it.filter(Char::isDigit).take(8) }, label = { Text(texts.pinCurrent) },
                                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                            )
                            pinError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = !pinSet || pin.length >= 4, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                // Mit gesetzter PIN nur nach erfolgreicher Pruefung (Fehlversuchszaehler/Sperre gelten).
                                when (val check = graph.parentalControl.verify(pin)) {
                                    PinCheck.Success, PinCheck.NoPinSet -> Unit
                                    is PinCheck.Wrong -> {
                                        pinError = texts.pinWrong(check.remainingAttempts)
                                        return@launch
                                    }
                                    is PinCheck.LockedOut -> {
                                        pending = null
                                        report(texts.pinLockedUntil(formatTime(check.untilMs)), true)
                                        return@launch
                                    }
                                }
                                pending = null
                                when (val outcome = manager.restoreCatching(payload)) {
                                    is RestoreOutcome.Success -> report(texts.backupImported(outcome.summary.failedSyncs), false)
                                    is RestoreOutcome.Failed ->
                                        report(if (outcome.rolledBack) texts.backupRestoreFailedRolledBack else texts.backupRestoreFailed, true)
                                }
                            } catch (e: Exception) {
                                report(texts.backupRestoreFailed, true)
                            } finally {
                                busy = false
                            }
                        }
                    }) { Text(texts.backupReplace) }
                },
                dismissButton = { TextButton(onClick = { pending = null }) { Text(texts.cancel) } },
            )
        }
    }
}
