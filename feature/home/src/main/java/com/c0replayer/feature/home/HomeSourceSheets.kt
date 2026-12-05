@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.c0replayer.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.c0replayer.core.data.source.SourceSummary
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.designsystem.component.GlassBottomSheet
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassChecklist
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.component.GlassInfoRow
import com.c0replayer.core.designsystem.component.GlassNavRow
import com.c0replayer.core.designsystem.component.GlassRadioRow
import com.c0replayer.core.designsystem.component.GlassSection
import com.c0replayer.core.designsystem.component.GlassSectionDivider
import com.c0replayer.core.designsystem.icons.C0reIcons
import java.text.DateFormat
import java.util.Date

private val SheetPadding = 24.dp

/** „Meine Playlists“: Auswahl der aktiven Quelle, Info je Zeile, Playlist hinzufügen. */
@Composable
internal fun PlaylistsSheet(
    sources: List<SourceSummary>,
    activeSourceId: Long?,
    onSelect: (Long?) -> Unit,
    onInfo: (Long) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassBottomSheet(onDismiss = onDismiss, title = { SheetTitle(stringResource(R.string.home_playlists_title)) }) {
        PlaylistsSheetContent(sources, activeSourceId, onSelect, onInfo, onAdd, onDismiss)
    }
}

@Composable
internal fun PlaylistsSheetContent(
    sources: List<SourceSummary>,
    activeSourceId: Long?,
    onSelect: (Long?) -> Unit,
    onInfo: (Long) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    run {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = SheetPadding).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlassSection {
                GlassRadioRow(
                    label = stringResource(R.string.home_all_playlists),
                    selected = activeSourceId == null,
                    onClick = { onSelect(null); onDismiss() },
                )
                sources.forEach { source ->
                    GlassSectionDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassRadioRow(
                            label = source.name,
                            selected = activeSourceId == source.id,
                            onClick = { onSelect(source.id); onDismiss() },
                            modifier = Modifier.weight(1f),
                        )
                        GlassIconButton(
                            icon = C0reIcons.Info,
                            contentDescription = stringResource(R.string.home_playlist_info, source.name),
                            onClick = { onInfo(source.id) },
                        )
                    }
                }
            }
            GlassSection {
                GlassNavRow(label = stringResource(R.string.home_add_playlist), onClick = onAdd)
            }
        }
    }
}

/** Detail einer Playlist: Serverinformationen (oder Eckdaten) und Aktionen. Löschen bewusst nur in den Einstellungen. */
@Composable
internal fun PlaylistDetailSheet(
    source: SourceSummary,
    onReload: () -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassBottomSheet(onDismiss = onDismiss, title = { SheetTitle(source.name) }) {
        PlaylistDetailSheetContent(source, onReload, onManage)
    }
}

@Composable
internal fun PlaylistDetailSheetContent(
    source: SourceSummary,
    onReload: () -> Unit,
    onManage: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val hasServerInfo = source.serverStatus != null || source.activeConnections != null || source.expiresAtMs != null
    run {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = SheetPadding).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (hasServerInfo) {
                GlassSection(title = stringResource(R.string.home_server_info)) {
                    source.serverStatus?.let {
                        GlassInfoRow(C0reIcons.Info, stringResource(R.string.home_info_status), it)
                    }
                    val active = source.activeConnections
                    val max = source.maxConnections
                    if (active != null) {
                        GlassInfoRow(
                            C0reIcons.Info,
                            stringResource(R.string.home_info_connections),
                            if (max != null) "$active / $max" else active.toString(),
                        )
                    }
                    source.expiresAtMs?.let {
                        GlassInfoRow(C0reIcons.Info, stringResource(R.string.home_info_expires), formatDate(it, locale))
                    }
                }
            } else {
                GlassSection(title = stringResource(R.string.home_server_info)) {
                    GlassInfoRow(C0reIcons.Info, stringResource(R.string.home_info_type), source.type)
                    val lastSync = source.lastSyncMs?.takeIf { it > 0L }
                    GlassInfoRow(
                        C0reIcons.Info,
                        stringResource(R.string.home_info_last_sync),
                        if (lastSync != null) formatDate(lastSync, locale) else stringResource(R.string.home_info_never),
                    )
                    GlassInfoRow(C0reIcons.Info, stringResource(R.string.home_info_channels), source.channelCount.toString())
                    GlassInfoRow(C0reIcons.Info, stringResource(R.string.home_info_movies), source.movieCount.toString())
                    GlassInfoRow(C0reIcons.Info, stringResource(R.string.home_info_series), source.seriesCount.toString())
                }
            }
            GlassSection(title = stringResource(R.string.home_settings_section)) {
                GlassNavRow(label = stringResource(R.string.home_reload), onClick = onReload)
                GlassSectionDivider()
                GlassNavRow(label = stringResource(R.string.home_edit_details), onClick = onManage)
                GlassSectionDivider()
                GlassNavRow(label = stringResource(R.string.home_manage_content), onClick = onManage)
                GlassSectionDivider()
                GlassNavRow(label = stringResource(R.string.home_manage_epg), onClick = onManage)
            }
        }
    }
}

/** „Playlist synchronisieren“: Checkliste aus dem [SyncStatus], Importbericht und „Fertig“. */
@Composable
internal fun SyncSheet(sourceId: Long, status: SyncStatus, onDone: () -> Unit) {
    GlassBottomSheet(onDismiss = onDone, title = { SheetTitle(stringResource(R.string.home_sync_title)) }) {
        SyncSheetContent(sourceId, status, onDone)
    }
}

@Composable
internal fun SyncSheetContent(sourceId: Long, status: SyncStatus, onDone: () -> Unit) {
    var lastIndex by remember { mutableIntStateOf(0) }
    if (status is SyncStatus.Running && status.sourceId == sourceId) lastIndex = HomeSyncSteps.stepIndex(status.phase)
    val states = HomeSyncSteps.states(status, sourceId, lastIndex)
    val labels = listOf(
        R.string.home_sync_step_server,
        R.string.home_sync_step_categories,
        R.string.home_sync_step_content,
        R.string.home_sync_step_epg,
        R.string.home_sync_step_save,
    ).map { stringResource(it) }
    run {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = SheetPadding).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlassChecklist(steps = labels.zip(states))
            when {
                status is SyncStatus.Finished && status.sourceId == sourceId -> {
                    val r = status.report
                    Text(
                        stringResource(
                            R.string.home_sync_report,
                            pluralStringResource(R.plurals.home_count_channels, r.channels, r.channels),
                            pluralStringResource(R.plurals.home_count_movies, r.movies, r.movies),
                            pluralStringResource(R.plurals.home_count_series, r.series, r.series),
                            pluralStringResource(R.plurals.home_count_programs, r.programs, r.programs),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    r.warnings.forEach { warning ->
                        Text(
                            syncWarningText(warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                status is SyncStatus.Failed && status.sourceId == sourceId ->
                    Text(
                        stringResource(R.string.home_sync_failed, syncFailureText(status)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
            }
            Spacer(Modifier.height(4.dp))
            GlassButton(onClick = onDone, style = GlassButtonStyle.Primary) {
                Text(stringResource(R.string.home_done))
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall)
}

private fun formatDate(ms: Long, locale: java.util.Locale): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(ms))
