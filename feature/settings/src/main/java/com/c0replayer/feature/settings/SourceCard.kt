package com.c0replayer.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.core.data.sync.SyncPhase
import com.c0replayer.core.data.sync.SyncReport
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.glass.GlassCard
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.SmoothCornerShape
import com.c0replayer.core.model.SourceConfig
import java.time.format.FormatStyle

/**
 * Quellenkarte aus Glas: Typ, Name, Status (Sync-Fortschritt als Ring + Leiste, Importbericht als Chips)
 * und Aktionen als Glas-Icon-Buttons. Klick auf die Karte oeffnet den Editor.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SourceCard(
    source: SourceConfig,
    status: SyncStatus,
    onEdit: () -> Unit,
    onSync: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val running = (status as? SyncStatus.Running)?.takeIf { it.sourceId == source.id }
    val failed = (status as? SyncStatus.Failed)?.takeIf { it.sourceId == source.id }
    val finished = (status as? SyncStatus.Finished)?.takeIf { it.sourceId == source.id }
    val locale = LocalConfiguration.current.locales[0]
    val syncedFormat = remember(locale) { LocalizedTimeFormat.dateTime(locale, FormatStyle.SHORT, FormatStyle.SHORT) }
    val numberFormat = remember(locale) { java.text.NumberFormat.getIntegerInstance(locale) }
    val lastSyncedAt = source.lastSyncedAt
    val subtitle = when {
        running != null -> stringResource(phaseLabel(running.phase)) +
            if (running.processed > 0) " · ${numberFormat.format(running.processed)}" else ""
        finished != null -> with(finished.report) {
            listOfNotNull(
                channels.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_channels, it, it) },
                movies.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_movies, it, it) },
                series.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_series, it, it) },
                programs.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_programs, it, it) },
            ).joinToString(" · ").ifEmpty { stringResource(R.string.settings_sync_nothing_found) } +
                warnings.firstOrNull()?.let { "\n" + syncWarningText(it) }.orEmpty()
        }
        lastSyncedAt != null -> stringResource(R.string.settings_last_synced, LocalizedTimeFormat.format(syncedFormat, lastSyncedAt))
        else -> stringResource(R.string.settings_never_synced)
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s),
        onClick = onEdit,
        shape = SmoothCornerShape(C0reTheme.radii.l),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
            IconTile(C0reIcons.LiveTv, busy = running != null)
            Column(Modifier.weight(1f)) {
                Text(source.type.label(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(
                    source.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (running != null) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().padding(top = C0reTheme.spacing.m).height(4.dp).clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = C0reTheme.extendedColors.progressTrack,
            )
        }
        if (failed != null) {
            InfoNote(stringResource(R.string.settings_sync_error, syncFailureText(failed)), Modifier.padding(top = C0reTheme.spacing.m))
        }
        if (finished != null) ImportChips(finished.report)
        Row(Modifier.fillMaxWidth().padding(top = C0reTheme.spacing.s), horizontalArrangement = Arrangement.End) {
            GlassIconButton(C0reIcons.Refresh, stringResource(R.string.settings_sync), onSync, enabled = running == null)
            GlassIconButton(C0reIcons.Qr, stringResource(R.string.settings_qr_share), onShare, modifier = Modifier.padding(start = C0reTheme.spacing.s))
            GlassIconButton(C0reIcons.Delete, stringResource(R.string.settings_remove), onDelete, modifier = Modifier.padding(start = C0reTheme.spacing.s))
        }
    }
}

/** Importbericht als Chips (uebersprungen/fehlerhaft/Duplikate); nur Werte > 0, Blau bzw. Grau. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportChips(report: SyncReport) {
    if (report.skipped + report.failed + report.duplicates <= 0) return
    val description = stringResource(
        R.string.settings_import_report,
        report.channels + report.movies + report.series,
        report.skipped,
        report.failed,
        report.duplicates,
    )
    FlowRow(
        Modifier.padding(top = C0reTheme.spacing.m).semantics(mergeDescendants = true) { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
    ) {
        if (report.skipped > 0) InfoPill(pluralStringResource(R.plurals.settings_chip_skipped, report.skipped, report.skipped), accent = false)
        if (report.failed > 0) InfoPill(pluralStringResource(R.plurals.settings_chip_failed, report.failed, report.failed), accent = true)
        if (report.duplicates > 0) InfoPill(pluralStringResource(R.plurals.settings_chip_duplicates, report.duplicates, report.duplicates), accent = false)
    }
}

@StringRes
internal fun phaseLabel(phase: SyncPhase): Int = when (phase) {
    SyncPhase.CONNECTING -> R.string.settings_phase_connecting
    SyncPhase.CHANNELS -> R.string.settings_phase_channels
    SyncPhase.MOVIES -> R.string.settings_phase_movies
    SyncPhase.SERIES -> R.string.settings_phase_series
    SyncPhase.EPG -> R.string.settings_phase_epg
    SyncPhase.CLEANUP -> R.string.settings_phase_cleanup
}
