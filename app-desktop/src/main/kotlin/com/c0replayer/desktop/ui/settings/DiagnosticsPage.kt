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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.c0replayer.core.common.diag.DiagnosticsSection
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassSection
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.desktop.diag.MpvCapabilities
import com.c0replayer.desktop.diag.SystemDiagnostics
import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.ui.diagBack
import com.c0replayer.desktop.ui.diagCopied
import com.c0replayer.desktop.ui.diagCopy
import com.c0replayer.desktop.ui.diagCount
import com.c0replayer.desktop.ui.diagExportDialog
import com.c0replayer.desktop.ui.diagExportJson
import com.c0replayer.desktop.ui.diagExportText
import com.c0replayer.desktop.ui.diagLoading
import com.c0replayer.desktop.ui.diagMore
import com.c0replayer.desktop.ui.diagPrivacyNote
import com.c0replayer.desktop.ui.diagRefresh
import com.c0replayer.desktop.ui.diagSaveFailed
import com.c0replayer.desktop.ui.diagSaved
import com.c0replayer.desktop.ui.diagSearch
import java.awt.FileDialog
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_SHOWN_ITEMS = 200

/** Systemdiagnose (Einstellungen -> Wiedergabe): Systemdaten, libmpv-Fähigkeiten und bereinigter Export. */
@Composable
internal fun DiagnosticsPage(e: SettingsEnv, renderMode: RenderMode, version: String, onBack: () -> Unit) {
    val t = e.texts
    var caps by remember { mutableStateOf<MpvCapabilities?>(SystemDiagnostics.cachedCapabilities()) }
    var loading by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(if (SystemDiagnostics.cachedCapabilities() == null) 1 else 0) }
    androidx.compose.runtime.LaunchedEffect(reload) {
        if (reload == 0) return@LaunchedEffect
        loading = true
        // mpv_initialize/terminate blockieren: nie auf dem UI-Thread.
        caps = withContext(Dispatchers.IO) { SystemDiagnostics.probeMpv() }
        loading = false
    }
    val sections = remember(caps, renderMode, version, t.de) {
        SystemDiagnostics.sections(version, renderMode, caps, t.de)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
        GlassButton(onClick = onBack, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Back) { Text(t.diagBack) }
        GlassButton(onClick = { if (!loading) reload++ }, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Refresh, enabled = !loading) {
            Text(t.diagRefresh)
        }
    }
    if (loading) Text(t.diagLoading, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    sections.forEachIndexed { index, section -> DiagnosticsCard(e, section, startExpanded = index < 3) }

    fun export(json: Boolean) {
        val text = if (json) SystemDiagnostics.exportJson(version, renderMode, caps) else SystemDiagnostics.exportText(version, renderMode, caps)
        e.scope.launch {
            val target = withContext(Dispatchers.IO) { chooseSaveFile(t.diagExportDialog, if (json) "c0replayer-diagnostics.json" else "c0replayer-diagnostics.txt") }
                ?: return@launch
            val ok = withContext(Dispatchers.IO) { runCatching { target.writeText(text, Charsets.UTF_8) }.isSuccess }
            e.message(if (ok) t.diagSaved else t.diagSaveFailed)
        }
    }
    SettingsGroup(footnote = t.diagPrivacyNote, rows = listOf({
        Row(
            Modifier.fillMaxWidth().padding(C0reTheme.spacing.l),
            horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassButton(onClick = { export(json = false) }) { Text(t.diagExportText) }
            GlassButton(onClick = { export(json = true) }, style = GlassButtonStyle.Secondary) { Text(t.diagExportJson) }
            GlassButton(onClick = {
                val text = SystemDiagnostics.exportText(version, renderMode, caps)
                runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null) }
                e.message(t.diagCopied)
            }, style = GlassButtonStyle.Secondary) { Text(t.diagCopy) }
        }
    }))
}

@Composable
private fun DiagnosticsCard(e: SettingsEnv, section: DiagnosticsSection, startExpanded: Boolean) {
    val t = e.texts
    var expanded by remember(section.title) { mutableStateOf(startExpanded) }
    var query by remember(section.title) { mutableStateOf("") }
    val summary = if (section.items.isNotEmpty()) t.diagCount(section.items.size) else ""
    GlassSection {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(C0reTheme.spacing.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(section.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                if (expanded) "$summary  –" else "$summary  +",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!expanded) return@GlassSection
        Column(Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l).padding(bottom = C0reTheme.spacing.l), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
            section.entries.forEach { (k, v) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                    Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.35f))
                    Text(v, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.65f))
                }
            }
            if (section.items.size > SEARCH_THRESHOLD) {
                GlassTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = t.diagSearch, leadingIcon = C0reIcons.Search)
            }
            val filtered = if (query.isBlank()) section.items else section.items.filter { it.contains(query, ignoreCase = true) }
            filtered.take(MAX_SHOWN_ITEMS).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            if (filtered.size > MAX_SHOWN_ITEMS) {
                Text(t.diagMore(filtered.size - MAX_SHOWN_ITEMS), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private const val SEARCH_THRESHOLD = 12

/** Dateidialog (blockierend). Liefert `null` bei Abbruch. */
private fun chooseSaveFile(title: String, defaultName: String): File? {
    val dialog = FileDialog(null as java.awt.Frame?, title, FileDialog.SAVE)
    dialog.file = defaultName
    dialog.isVisible = true
    val name = dialog.file
    val dir = dialog.directory
    dialog.dispose()
    return if (name == null || dir == null) null else File(dir, name)
}
