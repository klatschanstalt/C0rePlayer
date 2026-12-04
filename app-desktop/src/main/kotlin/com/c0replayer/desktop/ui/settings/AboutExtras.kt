package com.c0replayer.desktop.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.desktop.app.DesktopCrashLog
import com.c0replayer.desktop.ui.*
import java.awt.FileDialog
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PREVIEW_CHARS = 1_500

/** Letzter lokaler Absturzbericht (bereinigt): ansehen, kopieren, als Datei speichern, löschen. Kein Upload. */
@Composable
internal fun CrashReportSection(e: SettingsEnv) {
    val t = e.texts
    val log = DesktopCrashLog.current
    var revision by remember { mutableIntStateOf(0) }
    val report = remember(revision, log) { log?.read() }
    SettingsGroup(title = t.crashTitle, footnote = t.crashHint, rows = listOf({
        Column(Modifier.fillMaxWidth().padding(C0reTheme.spacing.l), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            if (report == null) {
                Text(t.crashNone, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(
                    report.take(PREVIEW_CHARS), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                    maxLines = 14, overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                    GlassButton(onClick = {
                        runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(report), null) }
                        e.message(t.crashCopied)
                    }, style = GlassButtonStyle.Secondary) { Text(t.crashCopy) }
                    GlassButton(onClick = {
                        e.scope.launch {
                            val target = withContext(Dispatchers.IO) { chooseCrashFile(t.crashSave) } ?: return@launch
                            withContext(Dispatchers.IO) { runCatching { target.writeText(report, Charsets.UTF_8) } }
                        }
                    }, style = GlassButtonStyle.Secondary) { Text(t.crashSave) }
                    GlassButton(onClick = {
                        log?.delete()
                        revision++
                        e.message(t.crashDeleted)
                    }, style = GlassButtonStyle.Ghost) { Text(t.crashDelete) }
                }
            }
        }
    }))
}

/** Hilfe (FAQ) und Änderungsprotokoll als aufklappbare Zeilen (wie auf der Android-Info-Seite). */
@Composable
internal fun HelpAndChangelog(e: SettingsEnv) {
    val t = e.texts
    SettingsGroup(title = t.helpTitle, rows = t.helpItems.map { (q, a) -> @Composable { ExpandableRow(q, a) } })
    SettingsGroup(title = t.changelogTitle, rows = t.changelogItems.map { (v, a) -> @Composable { ExpandableRow(v, a) } })
}

@Composable
private fun ExpandableRow(title: String, body: String) {
    var open by remember(title) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(if (open) "–" else "+", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun chooseCrashFile(title: String): File? {
    val dialog = FileDialog(null as java.awt.Frame?, title, FileDialog.SAVE)
    dialog.file = "c0replayer-crash-report.txt"
    dialog.isVisible = true
    val name = dialog.file
    val dir = dialog.directory
    dialog.dispose()
    return if (name == null || dir == null) null else File(dir, name)
}
