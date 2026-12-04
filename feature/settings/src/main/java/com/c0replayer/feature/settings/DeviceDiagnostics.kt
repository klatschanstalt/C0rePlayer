package com.c0replayer.feature.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.c0replayer.core.common.diag.DiagnosticsFormatter
import com.c0replayer.core.common.diag.DiagnosticsSection
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SEARCH_THRESHOLD = 12

/** Bereinigter Klartextbericht (keine URLs, Zugangsdaten, Benutzernamen; Pfade ohne Home). */
internal fun diagnosticsReportText(sections: List<DiagnosticsSection>): String =
    DiagnosticsFormatter.toText("C0rePlayer device diagnostics", sections, DeviceDiagnosticsCollector::sanitize)

private fun share(context: Context, text: String, chooserTitle: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Geraetediagnose (Einstellungen -> Wiedergabe): Codec-Inventar, FFmpeg-Status, HDR, Tunneling; Export per Teilen. */
@Composable
internal fun DeviceDiagnosticsPage(appVersion: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val titles = DiagnosticsTitles(
        device = stringResource(R.string.settings_diag_section_device),
        display = stringResource(R.string.settings_diag_section_display),
        ffmpeg = stringResource(R.string.settings_diag_section_ffmpeg),
        videoDecoders = stringResource(R.string.settings_diag_section_video),
        audioDecoders = stringResource(R.string.settings_diag_section_audio),
    )
    var sections by remember { mutableStateOf<List<DiagnosticsSection>?>(null) }
    LaunchedEffect(appVersion) {
        sections = withContext(Dispatchers.Default) { DeviceDiagnosticsCollector.collect(context, appVersion, titles) }
    }
    BackHandler(onBack = onBack)
    val shareTitle = stringResource(R.string.settings_diag_share)
    val loaded = sections
    LazyColumn(modifier, contentPadding = PaddingValues(top = C0reTheme.spacing.s, bottom = C0reTheme.spacing.xxl)) {
        item(key = "nav") {
            GlassGroup(rows = listOf(
                { ClickRow(stringResource(R.string.settings_diag_back), null, C0reIcons.Back, onBack) },
                {
                    ClickRow(
                        shareTitle, stringResource(R.string.settings_diag_privacy), C0reIcons.Info,
                    ) { loaded?.let { share(context, diagnosticsReportText(it), shareTitle) } }
                },
            ))
        }
        if (loaded == null) {
            item(key = "loading") {
                Text(
                    stringResource(R.string.settings_diag_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(C0reTheme.spacing.l),
                )
            }
        } else {
            loaded.forEachIndexed { index, section -> sectionItems(index, section) }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.sectionItems(index: Int, section: DiagnosticsSection) {
    item(key = "section-$index") { DiagnosticsSectionCard(index, section) }
}

@Composable
private fun DiagnosticsSectionCard(index: Int, section: DiagnosticsSection) {
    var expanded by rememberSaveable(index) { mutableStateOf(index < 2) }
    var query by rememberSaveable(index) { mutableStateOf("") }
    val count = if (section.items.isNotEmpty()) stringResource(R.string.settings_diag_count, section.items.size) else ""
    GlassGroup(rows = listOf({
        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(C0reTheme.spacing.l),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
            ) {
                Text(section.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(count, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (expanded) {
                androidx.compose.foundation.layout.Column(
                    Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l).padding(bottom = C0reTheme.spacing.l),
                    verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
                ) {
                    section.entries.forEach { (k, v) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                            Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.4f))
                            Text(v, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.6f))
                        }
                    }
                    if (section.items.size > SEARCH_THRESHOLD) {
                        GlassTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = stringResource(R.string.settings_diag_search))
                    }
                    val shown = if (query.isBlank()) section.items else section.items.filter { it.contains(query, ignoreCase = true) }
                    shown.take(MAX_ITEMS).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }))
}

private const val MAX_ITEMS = 250
