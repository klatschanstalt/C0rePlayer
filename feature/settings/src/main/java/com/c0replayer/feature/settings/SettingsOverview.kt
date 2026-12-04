package com.c0replayer.feature.settings

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.feature.settings.update.LocalUpdateViewModel
import com.c0replayer.feature.settings.update.UpdatesSectionContent
import com.c0replayer.core.data.sync.SyncPhase
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.component.GlassInfoRow
import com.c0replayer.core.designsystem.component.GlassNavRow
import com.c0replayer.core.designsystem.component.GlassSection
import com.c0replayer.core.designsystem.component.GlassSectionDivider
import com.c0replayer.core.designsystem.component.GlassStepper
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.SourceConfig
import java.time.format.FormatStyle

/** Uebersicht: Bereiche in Glas-Sektionen mit Ueberschrift (null = ohne Ueberschrift). */
private class OverviewGroup(@StringRes val title: Int?, val sections: List<SettingsSection>)

private val OVERVIEW_GROUPS = listOf(
    OverviewGroup(null, listOf(SettingsSection.SOURCES, SettingsSection.EPG_SYNC)),
    OverviewGroup(
        R.string.settings_group_general,
        listOf(SettingsSection.APPEARANCE, SettingsSection.PLAYBACK, SettingsSection.SUBTITLES, SettingsSection.ADVANCED),
    ),
    OverviewGroup(R.string.settings_group_profiles, listOf(SettingsSection.PARENTAL, SettingsSection.PROFILES)),
    OverviewGroup(R.string.settings_group_integrations, listOf(SettingsSection.SERVICES)),
    OverviewGroup(R.string.settings_group_storage, listOf(SettingsSection.STORAGE)),
    OverviewGroup(R.string.settings_group_info, listOf(SettingsSection.ABOUT)),
)

@Composable
internal fun SectionList(
    selected: SettingsSection?,
    onSelect: (SettingsSection) -> Unit,
    appVersion: String,
    modifier: Modifier,
) {
    val startFocus = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    // Startfokus nur bei D-Pad/Tastatur, damit Touch-Geraete keinen Fokusrahmen zeigen.
    LaunchedEffect(Unit) {
        if (inputMode == InputMode.Keyboard) runCatching { startFocus.requestFocus() }
    }
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = C0reTheme.spacing.l, end = C0reTheme.spacing.l, top = C0reTheme.spacing.s, bottom = C0reTheme.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.l),
    ) {
        items(OVERVIEW_GROUPS.size, key = { OVERVIEW_GROUPS[it].sections.first().name }, contentType = { "SettingsOverview-OVERVIEW_GROUPS" }) { index ->
            val group = OVERVIEW_GROUPS[index]
            GlassSection(title = group.title?.let { stringResource(it) }) {
                group.sections.forEachIndexed { i, section ->
                    if (i > 0) GlassSectionDivider()
                    val isSelected = section == selected
                    val focusTarget = if (selected == null) section == SettingsSection.SOURCES else isSelected
                    GlassNavRow(
                        label = stringResource(section.titleRes()),
                        onClick = { onSelect(section) },
                        icon = section.icon(),
                        modifier = Modifier
                            .then(if (focusTarget) Modifier.focusRequester(startFocus) else Modifier)
                            .then(if (isSelected) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) else Modifier)
                            .semantics { this.selected = isSelected },
                    )
                }
            }
        }
        item(key = "version") {
            Text(
                stringResource(R.string.settings_overview_version, appVersion.ifBlank { "-" }),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = C0reTheme.spacing.l),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** Zahlenwert als Stepper "- Wert +" (ersetzt den frueheren Slider; Schrittweite = Bereich / (steps + 1)). */
@Composable
internal fun StepperRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, label: String, steps: Int, onChange: (Float) -> Unit) {
    val step = (range.endInclusive - range.start) / (steps + 1)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        GlassStepper(
            value = label,
            onDecrement = { onChange((value - step).coerceIn(range)) },
            onIncrement = { onChange((value + step).coerceIn(range)) },
            decrementEnabled = value - step >= range.start - step / 2,
            incrementEnabled = value + step <= range.endInclusive + step / 2,
        )
    }
}

/** Aufklappbare Zeile (Hilfe/Aenderungsprotokoll). */
@Composable
private fun ExpandableRow(title: String, body: String) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { expanded = !expanded }
            .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        AnimatedVisibility(expanded) {
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = C0reTheme.spacing.s),
            )
        }
    }
}

/** Hilfe (FAQ) und Aenderungsprotokoll als aufklappbare Zeilen auf der Info-Seite. */
internal fun LazyListScope.helpAndChangelogItems() {
    item(key = "updates") {
        val updates = LocalUpdateViewModel.current
        if (updates != null) {
            GlassSection(title = stringResource(R.string.settings_update_title)) { UpdatesSectionContent(updates) }
        }
    }
    item(key = "privacy") {
        GlassSection(title = stringResource(R.string.settings_privacy_title)) {
            PrivacyPolicyRow()
            GlassSectionDivider()
            OpenSourceLicensesRow()
        }
    }
    item(key = "help") {
        GlassSection(title = stringResource(R.string.settings_help_title)) {
            HELP_ITEMS.forEachIndexed { i, (q, a) ->
                if (i > 0) GlassSectionDivider()
                ExpandableRow(stringResource(q), stringResource(a))
            }
        }
    }
    item(key = "changelog") {
        GlassSection(title = stringResource(R.string.settings_changelog_title)) {
            CHANGELOG_ITEMS.forEachIndexed { i, (v, a) ->
                if (i > 0) GlassSectionDivider()
                ExpandableRow(stringResource(v), stringResource(a))
            }
        }
    }
}

private val HELP_ITEMS = listOf(
    R.string.settings_help_q_sources to R.string.settings_help_a_sources,
    R.string.settings_help_q_epg to R.string.settings_help_a_epg,
    R.string.settings_help_q_pip to R.string.settings_help_a_pip,
    R.string.settings_help_q_backup to R.string.settings_help_a_backup,
)

private val CHANGELOG_ITEMS = listOf(
    R.string.settings_changelog_v210 to R.string.settings_changelog_v210_body,
    R.string.settings_changelog_v203 to R.string.settings_changelog_v203_body,
    R.string.settings_changelog_v201 to R.string.settings_changelog_v201_body,
)

/** Quellen-Liste als Sektion; Klick oeffnet die Detailseite der Quelle. */
@Composable
internal fun SourceListSection(sources: List<SourceConfig>, onOpen: (SourceConfig) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { LocalizedTimeFormat.dateTime(locale, FormatStyle.SHORT, FormatStyle.SHORT) }
    GlassSection(modifier = Modifier.padding(top = C0reTheme.spacing.s)) {
        sources.forEachIndexed { i, source ->
            if (i > 0) GlassSectionDivider()
            val synced = source.lastSyncedAt?.let { stringResource(R.string.settings_last_synced, LocalizedTimeFormat.format(format, it)) }
                ?: stringResource(R.string.settings_never_synced)
            GlassNavRow(
                label = source.name,
                onClick = { onOpen(source) },
                icon = C0reIcons.LiveTv,
                trailingText = source.type.label() + " · " + synced,
            )
        }
    }
}

/** Detailseite einer Quelle: Infos, Sync-Checkliste, Aktionen. [onBack] nur im zweispaltigen Layout (sonst Kopfleiste). */
@Composable
internal fun SourceDetailPage(
    source: SourceConfig,
    status: SyncStatus,
    actions: SettingsActions,
    onBack: (() -> Unit)?,
    modifier: Modifier,
) {
    val running = (status as? SyncStatus.Running)?.takeIf { it.sourceId == source.id }
    val failed = (status as? SyncStatus.Failed)?.takeIf { it.sourceId == source.id }
    val finished = (status as? SyncStatus.Finished)?.takeIf { it.sourceId == source.id }
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { LocalizedTimeFormat.dateTime(locale, FormatStyle.SHORT, FormatStyle.SHORT) }
    val never = stringResource(R.string.settings_never_synced)
    LazyColumn(modifier, contentPadding = PaddingValues(top = C0reTheme.spacing.s, bottom = C0reTheme.spacing.xxl)) {
        if (onBack != null) {
            item(key = "back") {
                Row(Modifier.padding(horizontal = C0reTheme.spacing.l), verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(C0reIcons.Back, stringResource(R.string.settings_back), onBack)
                    Text(source.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = C0reTheme.spacing.m))
                }
            }
        }
        item(key = "info") {
            GlassSection(title = stringResource(R.string.settings_source_details)) {
                GlassInfoRow(C0reIcons.Info, stringResource(R.string.settings_source_type), source.type.label())
                source.username?.takeIf { it.isNotBlank() }?.let {
                    GlassSectionDivider()
                    GlassInfoRow(C0reIcons.Profile, stringResource(R.string.settings_source_username), it)
                }
                GlassSectionDivider()
                GlassInfoRow(
                    C0reIcons.Refresh,
                    stringResource(R.string.settings_sync),
                    source.lastSyncedAt?.let { LocalizedTimeFormat.format(format, it) } ?: never,
                )
                GlassSectionDivider()
                GlassInfoRow(C0reIcons.Epg, stringResource(R.string.settings_source_epg_offset), "${source.epgOffsetMinutes}")
                finished?.report?.let { r ->
                    GlassSectionDivider()
                    GlassInfoRow(
                        C0reIcons.LiveTv,
                        stringResource(R.string.settings_source_stats),
                        stringResource(
                            R.string.settings_source_stats_value,
                            pluralStringResource(R.plurals.settings_count_channels, r.channels, r.channels),
                            pluralStringResource(R.plurals.settings_count_movies, r.movies, r.movies),
                            pluralStringResource(R.plurals.settings_count_series, r.series, r.series),
                            pluralStringResource(R.plurals.settings_count_programs, r.programs, r.programs),
                        ),
                    )
                }
            }
        }
        if (running != null || failed != null || finished != null) {
            item(key = "checklist") {
                GlassSection(title = stringResource(R.string.settings_source_sync_progress)) {
                    SyncChecklist(running?.phase, failed != null, finished != null)
                    failed?.let { InfoNote(stringResource(R.string.settings_sync_error, syncFailureText(it)), Modifier.padding(C0reTheme.spacing.m)) }
                }
            }
        }
        item(key = "actions") {
            GlassSection {
                GlassNavRow(stringResource(R.string.settings_sync), { actions.syncSource(source) }, icon = C0reIcons.Refresh, enabled = running == null)
                GlassSectionDivider()
                GlassNavRow(stringResource(R.string.settings_source_edit_title), { actions.editSource(source) }, icon = C0reIcons.Edit)
                GlassSectionDivider()
                GlassNavRow(stringResource(R.string.settings_qr_share), { actions.shareSourceQr(source) }, icon = C0reIcons.Qr)
                GlassSectionDivider()
                GlassNavRow(stringResource(R.string.settings_manage_categories), { actions.openCategoryEditor() }, icon = C0reIcons.Category)
            }
        }
        item(key = "delete") {
            GlassSection(modifier = Modifier.padding(top = C0reTheme.spacing.s)) {
                GlassNavRow(stringResource(R.string.settings_remove), { actions.deleteSource(source) }, icon = C0reIcons.Delete)
            }
        }
    }
}

/** Sync-Phasen als Checkliste: erledigt (Haken), laufend (Ring), offen (Punkt). */
@Composable
private fun SyncChecklist(current: SyncPhase?, failed: Boolean, finished: Boolean) {
    val phases = SyncPhase.entries
    Column(Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
        phases.forEach { phase ->
            val done = finished || (current != null && phase.ordinal < current.ordinal)
            val active = current == phase
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                when {
                    done -> Icon(C0reIcons.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    active -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                    else -> Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
                Text(
                    stringResource(phaseLabel(phase)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (done || active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (failed) Text(stringResource(R.string.settings_source_sync_failed), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}
