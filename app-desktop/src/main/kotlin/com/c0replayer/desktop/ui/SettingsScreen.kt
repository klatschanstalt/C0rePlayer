package com.c0replayer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.designsystem.component.GlassSection
import com.c0replayer.core.designsystem.component.GlassNavRow
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DesktopSettings
import com.c0replayer.desktop.mpv.LibMpv
import com.c0replayer.desktop.ui.settings.AudioVideoPage
import com.c0replayer.desktop.app.DesktopUpdater
import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.ui.settings.AboutPage
import com.c0replayer.desktop.ui.settings.AdvancedPage
import com.c0replayer.desktop.ui.settings.AppearancePage
import com.c0replayer.desktop.ui.settings.CategoriesPage
import com.c0replayer.desktop.external.ExternalPlayerLauncher
import com.c0replayer.desktop.ui.settings.DiagnosticsPage
import com.c0replayer.desktop.ui.settings.ExternalPlayersPage
import com.c0replayer.desktop.ui.settings.SourcesPage
import com.c0replayer.desktop.ui.settings.EpgSyncPage
import com.c0replayer.desktop.ui.settings.ParentalSection
import com.c0replayer.desktop.ui.settings.PlaybackPage
import com.c0replayer.desktop.ui.settings.ProfilesSection
import com.c0replayer.desktop.ui.settings.ServicesPage
import com.c0replayer.desktop.ui.settings.SectionIcons
import com.c0replayer.desktop.ui.settings.SettingsCard
import com.c0replayer.desktop.ui.settings.SettingsEnv
import com.c0replayer.desktop.ui.settings.SettingsSection
import com.c0replayer.desktop.ui.settings.StoragePage
import com.c0replayer.desktop.ui.settings.SubtitlesPage
import java.io.File

const val PRIVACY_URL = "https://c0re.pw/privacy/"

private class OverviewGroup(val title: Texts.() -> String?, val sections: List<SettingsSection>)

// Gliederung wie Android (SettingsOverview). Der Bereich "Quellen" hat auf dem Desktop einen eigenen Menuepunkt;
// "Updates" ist neu und kommt vor "Diagnose & Über".
private val OVERVIEW_GROUPS = listOf(
    OverviewGroup({ null }, listOf(SettingsSection.SOURCES, SettingsSection.CATEGORIES, SettingsSection.EPG_SYNC)),
    OverviewGroup({ stGroupGeneral }, listOf(SettingsSection.APPEARANCE, SettingsSection.PLAYBACK, SettingsSection.SUBTITLES, SettingsSection.ADVANCED)),
    OverviewGroup({ stGroupProfiles }, listOf(SettingsSection.PARENTAL, SettingsSection.PROFILES)),
    OverviewGroup({ stGroupIntegrations }, listOf(SettingsSection.SERVICES)),
    OverviewGroup({ stGroupStorage }, listOf(SettingsSection.STORAGE)),
    OverviewGroup({ stGroupInfo }, listOf(SettingsSection.UPDATES, SettingsSection.ABOUT)),
)

private fun Texts.title(section: SettingsSection): String = when (section) {
    SettingsSection.SOURCES -> stSectionSources
    SettingsSection.CATEGORIES -> stManageCategories
    SettingsSection.EPG_SYNC -> stSectionEpgSync
    SettingsSection.APPEARANCE -> stSectionAppearance
    SettingsSection.PLAYBACK -> stSectionPlayback
    SettingsSection.SUBTITLES -> stSectionSubtitles
    SettingsSection.ADVANCED -> stSectionAdvanced
    SettingsSection.PARENTAL -> stSectionParental
    SettingsSection.PROFILES -> stSectionProfiles
    SettingsSection.SERVICES -> stSectionServices
    SettingsSection.STORAGE -> stSectionStorage
    SettingsSection.UPDATES -> updTitle
    SettingsSection.ABOUT -> stSectionAbout
}

@Composable
fun SettingsScreen(
    graph: AppGraph,
    texts: Texts,
    dataDir: File,
    renderMode: RenderMode,
    onRenderMode: (RenderMode) -> Unit,
    version: String,
    updater: DesktopUpdater,
    externalPlayers: ExternalPlayerLauncher? = null,
    desktopSettings: DesktopSettings? = null,
    lib: LibMpv? = null,
    onOpenSources: () -> Unit = {},
) {
    val prefs by graph.preferences.preferences.collectAsState(initial = UserPreferences())
    val scope = rememberCoroutineScope()
    var section by remember { mutableStateOf(SettingsSection.SOURCES) }
    var message by remember { mutableStateOf<String?>(null) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showExternal by remember { mutableStateOf(false) }
    var showAudioVideo by remember { mutableStateOf(false) }
    LaunchedEffect(section) { message = null; showDiagnostics = false; showExternal = false; showAudioVideo = false }
    val env = SettingsEnv(graph, texts, prefs, scope) { message = it }

    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(texts.navSettings, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 8.dp))
            OVERVIEW_GROUPS.forEach { group ->
                GlassSection(title = group.title(texts)) {
                    group.sections.forEach { s ->
                        GlassNavRow(
                            label = texts.title(s),
                            modifier = if (s == section) {
                                Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_ROW_ALPHA))
                            } else {
                                Modifier
                            },
                            onClick = { section = s },
                            icon = SectionIcons[s],
                        )
                    }
                }
            }
            Text(
                "C0rePlayer $version",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
        ) {
            Text(texts.title(section), style = MaterialTheme.typography.headlineSmall)
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium) }
            Column(Modifier.fillMaxWidth().widthIn720(), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                when (section) {
                    SettingsSection.SOURCES -> SourcesPage(env, onOpenSources)
                    SettingsSection.CATEGORIES -> CategoriesPage(env)
                    SettingsSection.EPG_SYNC -> EpgSyncPage(env)
                    SettingsSection.APPEARANCE -> AppearancePage(env)
                    SettingsSection.PLAYBACK -> if (showDiagnostics) {
                        DiagnosticsPage(env, renderMode, version) { showDiagnostics = false }
                    } else if (showAudioVideo && desktopSettings != null) {
                        AudioVideoPage(env, desktopSettings, lib) { showAudioVideo = false }
                    } else if (showExternal && externalPlayers != null) {
                        ExternalPlayersPage(env, externalPlayers) { showExternal = false }
                    } else {
                        PlaybackPage(
                            env, renderMode, onRenderMode,
                            onOpenDiagnostics = { showDiagnostics = true },
                            onOpenExternalPlayers = externalPlayers?.let { { showExternal = true } },
                            onOpenAudioVideo = desktopSettings?.let { { showAudioVideo = true } },
                        )
                    }
                    SettingsSection.SUBTITLES -> SubtitlesPage(env)
                    SettingsSection.ADVANCED -> AdvancedPage(env)
                    SettingsSection.PARENTAL -> SettingsCard { ParentalSection(graph, texts) }
                    SettingsSection.PROFILES -> SettingsCard { ProfilesSection(graph, texts) }
                    SettingsSection.SERVICES -> ServicesPage(env)
                    SettingsSection.STORAGE -> StoragePage(env, dataDir)
                    SettingsSection.UPDATES -> SettingsCard { UpdateSection(updater, texts) }
                    SettingsSection.ABOUT -> AboutPage(env, dataDir, version)
                }
            }
        }
    }
}

private fun Modifier.widthIn720(): Modifier = this.then(Modifier.widthIn(max = 720.dp))

private const val SELECTED_ROW_ALPHA = 0.16f
