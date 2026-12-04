package com.c0replayer.desktop.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.c0replayer.core.designsystem.component.GlassNavRow
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.desktop.ui.label
import com.c0replayer.desktop.ui.stAddSourceTypes
import com.c0replayer.desktop.ui.stSourcesEmpty
import com.c0replayer.desktop.ui.stSyncAll
import com.c0replayer.desktop.ui.stSyncAllStarted
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

/** Quellen-Einstellungen: Liste, "Quelle hinzufuegen" und "Alle abgleichen" (Verwaltung im Quellen-Bereich). */
@Composable
internal fun SourcesPage(e: SettingsEnv, onOpenSources: () -> Unit) {
    val t = e.texts
    val sources by remember { e.graph.sources.sources() }.collectAsState(emptyList<SourceConfig>())
    if (sources.isEmpty()) {
        InfoText(t.stSourcesEmpty)
    } else {
        SettingsGroup(rows = sources.map { source ->
            @Composable {
                GlassNavRow(
                    label = source.name,
                    onClick = onOpenSources,
                    icon = C0reIcons.Add,
                    trailingText = "${source.type.label()} - " +
                        (source.lastSyncedAt?.let { "${t.lastSynced} ${formatSynced(it)}" } ?: t.neverSynced),
                )
            }
        })
    }
    SettingsGroup(footnote = t.stAddSourceTypes, rows = listOf(
        { GlassNavRow(t.addSource, onClick = onOpenSources, icon = C0reIcons.Add) },
        {
            GlassNavRow(t.stSyncAll, icon = C0reIcons.Refresh, enabled = sources.isNotEmpty(), onClick = {
                e.scope.launch { runCatching { e.graph.sync.syncAll() } }
                e.message(t.stSyncAllStarted)
            })
        },
    ))
}

private fun formatSynced(ms: Long): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.ofEpochMilli(ms))
