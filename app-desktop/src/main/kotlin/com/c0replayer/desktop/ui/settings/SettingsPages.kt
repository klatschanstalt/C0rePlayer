package com.c0replayer.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import com.c0replayer.core.datastore.SyncInterval
import com.c0replayer.core.datastore.ThemeMode
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassInfoRow
import com.c0replayer.core.designsystem.component.GlassNavRow
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.component.GlassToggleRow
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.DecoderMode
import com.c0replayer.core.model.FrameRateMode
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.core.model.UserAgents
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.mpv.RenderMode
import com.c0replayer.desktop.ui.PRIVACY_URL
import com.c0replayer.desktop.ui.Texts
import com.c0replayer.desktop.ui.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File
import java.net.URI
import kotlin.math.roundToInt

/** Gemeinsamer Zustand der Einstellungsseiten. */
internal class SettingsEnv(
    val graph: AppGraph,
    val texts: Texts,
    val prefs: UserPreferences,
    val scope: CoroutineScope,
    val message: (String) -> Unit,
) {
    val player: PlayerSettings get() = prefs.player
    fun updatePlayer(transform: (PlayerSettings) -> PlayerSettings) {
        scope.launch { graph.preferences.updatePlayer(transform) }
    }
    fun updatePrefs(transform: (UserPreferences) -> UserPreferences) {
        scope.launch { graph.preferences.update(transform) }
    }
}

@Composable
internal fun EpgSyncPage(e: SettingsEnv) {
    val t = e.texts
    SettingsGroup(rows = listOf({
        ChoiceRow(
            t.stBackgroundSync,
            SyncInterval.entries.map { it to if (it == SyncInterval.OFF) t.stSyncOff else t.stEveryHours(it.hours) },
            e.prefs.backgroundSync,
        ) { v -> e.updatePrefs { it.copy(backgroundSync = v) } }
    }))
    SettingsGroup(rows = listOf(
        {
            StepperRow(
                t.stEpgOffset, e.player.epgGlobalOffsetMinutes.toFloat(), -180f..180f,
                t.stMinutes(e.player.epgGlobalOffsetMinutes), steps = 23,
            ) { v -> e.updatePlayer { it.copy(epgGlobalOffsetMinutes = (v / 15f).roundToInt() * 15) } }
        },
        {
            StepperRow(t.stEpgKeep, e.prefs.epgDaysToKeep.toFloat(), 1f..14f, t.stDays(e.prefs.epgDaysToKeep), steps = 12) { v ->
                e.updatePrefs { it.copy(epgDaysToKeep = v.roundToInt()) }
            }
        },
        { GlassToggleRow(t.stReminders, e.prefs.remindersEnabled, { v -> e.updatePrefs { it.copy(remindersEnabled = v) } }) },
        {
            StepperRow(t.stReminderLead, e.prefs.reminderLeadMinutes.toFloat(), 0f..30f, t.stMinutes(e.prefs.reminderLeadMinutes), steps = 5) { v ->
                e.updatePrefs { it.copy(reminderLeadMinutes = (v / 5f).roundToInt() * 5) }
            }
        },
    ))
    InfoText(t.stRemindersSummary)
    SettingsGroup(rows = listOf({ GlassToggleRow(t.stWifiOnly, e.prefs.syncWifiOnly, { v -> e.updatePrefs { it.copy(syncWifiOnly = v) } }) }))
    InfoText(t.stWifiOnlyReason)
}

@Composable
internal fun AppearancePage(e: SettingsEnv) {
    val t = e.texts
    SettingsGroup(rows = listOf(
        {
            ChoiceRow(
                t.stTheme,
                listOf(
                    "system" to t.stThemeSystem, "light" to t.stThemeLight, "dark" to t.stThemeDark, "oled" to t.stThemeOled,
                ),
                when {
                    e.prefs.themeMode == ThemeMode.SYSTEM -> "system"
                    e.prefs.themeMode == ThemeMode.LIGHT -> "light"
                    e.prefs.oledBlack -> "oled"
                    else -> "dark"
                },
            ) { v ->
                e.updatePrefs {
                    when (v) {
                        "system" -> it.copy(themeMode = ThemeMode.SYSTEM)
                        "light" -> it.copy(themeMode = ThemeMode.LIGHT)
                        "oled" -> it.copy(themeMode = ThemeMode.DARK, oledBlack = true)
                        else -> it.copy(themeMode = ThemeMode.DARK, oledBlack = false)
                    }
                }
            }
        },
        { GlassToggleRow(t.stGlass, e.prefs.glassEffects, { v -> e.updatePrefs { it.copy(glassEffects = v) } }) },
    ))
    InfoText(t.stGlassSummary)
    SettingsGroup(rows = listOf({ GlassToggleRow(t.stDynamicColor, e.prefs.dynamicColor, { v -> e.updatePrefs { it.copy(dynamicColor = v) } }) }))
    InfoText(t.stDynamicColorReason)
}

@Composable
internal fun PlaybackPage(e: SettingsEnv, renderMode: RenderMode, onRenderMode: (RenderMode) -> Unit, onOpenDiagnostics: () -> Unit = {}, onOpenExternalPlayers: (() -> Unit)? = null, onOpenAudioVideo: (() -> Unit)? = null) {
    val t = e.texts
    SettingsGroup(rows = listOf(
        {
            StepperRow(t.stSeekStep, e.player.seekIncrementMs / 1000f, 5f..60f, t.stSeconds(e.player.seekIncrementMs / 1000), steps = 10) { v ->
                e.updatePlayer { it.copy(seekIncrementMs = v.roundToInt() * 1000) }
            }
        },
        { LanguageRow(t.stPreferredAudio, e.player.preferredAudioLanguage) { v -> e.updatePlayer { it.copy(preferredAudioLanguage = v) } } },
        {
            GlassToggleRow(t.stSmartReconnect, e.player.smartReconnect, { v -> e.updatePlayer { it.copy(smartReconnect = v) } })
        },
        {
            StepperRow(t.stMaxReconnects, e.player.maxReconnectAttempts.toFloat(), 1f..20f, "${e.player.maxReconnectAttempts}", steps = 18) { v ->
                e.updatePlayer { it.copy(maxReconnectAttempts = v.roundToInt()) }
            }
        },
    ))
    InfoText(t.stSmartReconnectSummary)
    SettingsGroup(rows = listOf({
        UserAgentPicker(
            texts = t,
            rawValue = UserAgents.format(e.prefs.defaultUserAgents),
            onRawChange = { raw -> e.updatePrefs { it.copy(defaultUserAgents = UserAgents.parse(raw)) } },
            title = t.stDefaultUserAgent,
            modifier = Modifier.padding(C0reTheme.spacing.l),
        )
    }))
    InfoText(t.stDefaultUserAgentSummary)
    SettingsGroup(footnote = t.stFrameRateDesktopHint, rows = listOf({
        ChoiceRow(
            t.stFrameRate,
            listOf(
                FrameRateMode.OFF to t.stFrameRateOff,
                FrameRateMode.SEAMLESS to t.stFrameRateSeamless,
                FrameRateMode.ALWAYS to t.stFrameRateAlways,
            ),
            e.player.frameRateMode,
        ) { v -> e.updatePlayer { it.copy(frameRateMode = v) } }
    }))
    SettingsGroup(rows = listOf(
        { GlassToggleRow(t.stNightMode, e.player.nightMode, { v -> e.updatePlayer { it.copy(nightMode = v) } }) },
        { GlassToggleRow(t.stAutoPip, e.player.autoEnterPip, { v -> e.updatePlayer { it.copy(autoEnterPip = v) } }) },
        { GlassToggleRow(t.stBackgroundPlayback, e.player.backgroundPlayback, { v -> e.updatePlayer { it.copy(backgroundPlayback = v) } }) },
    ))
    InfoText(t.stNightModeSummary)
    InfoText(t.stAutoPipSummary)
    InfoText(t.stBackgroundPlaybackSummary)
    SettingsGroup(rows = listOf({ GlassToggleRow(t.stTunneling, e.player.tunneling, { v -> e.updatePlayer { it.copy(tunneling = v) } }) }))
    InfoText(t.stTunnelingReason)
    SettingsGroup(footnote = t.renderHint, rows = listOf({
        ChoiceRow(
            t.renderMode,
            listOf(RenderMode.Native to t.renderNative, RenderMode.Software to t.renderSoftware),
            renderMode,
            onRenderMode,
        )
    }))
    if (onOpenAudioVideo != null) {
        SettingsGroup(footnote = t.avSummary, rows = listOf({
            GlassNavRow(t.avTitle, onClick = onOpenAudioVideo, icon = C0reIcons.Audio)
        }))
    }
    SettingsGroup(footnote = t.diagSummary, rows = listOf({
        GlassNavRow(t.diagTitle, onClick = onOpenDiagnostics, icon = C0reIcons.Info)
    }))
    if (onOpenExternalPlayers != null) {
        SettingsGroup(footnote = t.extSummary, rows = listOf({
            GlassNavRow(t.extTitle, onClick = onOpenExternalPlayers, icon = C0reIcons.Info)
        }))
    }
}

@Composable
internal fun SubtitlesPage(e: SettingsEnv) {
    val t = e.texts
    val style = e.player.subtitleStyle
    val bg = when {
        style.backgroundColor ushr 24 == 0L -> 0
        style.backgroundColor ushr 24 >= 0xF0L -> 2
        else -> 1
    }
    SettingsGroup(rows = listOf(
        { GlassToggleRow(t.stSubtitlesEnabled, e.player.subtitlesEnabled, { v -> e.updatePlayer { it.copy(subtitlesEnabled = v) } }) },
        { LanguageRow(t.stPreferredSubtitles, e.player.preferredSubtitleLanguage) { v -> e.updatePlayer { it.copy(preferredSubtitleLanguage = v) } } },
        {
            StepperRow(t.stSubtitleSize, style.textSizeScale, 0.5f..2f, t.stPercent((style.textSizeScale * 100).roundToInt()), steps = 14) { v ->
                e.updatePlayer { it.copy(subtitleStyle = it.subtitleStyle.copy(textSizeScale = (v * 10).roundToInt() / 10f)) }
            }
        },
        {
            ChoiceRow(
                t.stSubtitleBackground,
                listOf(0 to t.stSubtitleBgNone, 1 to t.stSubtitleBgSemi, 2 to t.stSubtitleBgSolid),
                bg,
            ) { v ->
                val color = when (v) { 0 -> 0x00000000L; 1 -> 0x80000000L; else -> 0xFF000000L }
                e.updatePlayer { it.copy(subtitleStyle = it.subtitleStyle.copy(backgroundColor = color)) }
            }
        },
        {
            GlassToggleRow(t.stSubtitleOutline, style.edgeOutline, { v ->
                e.updatePlayer { it.copy(subtitleStyle = it.subtitleStyle.copy(edgeOutline = v)) }
            })
        },
    ))
    InfoText(t.stSubtitleOutlineSummary)
}

@Composable
internal fun AdvancedPage(e: SettingsEnv) {
    val t = e.texts
    SettingsGroup(rows = listOf({ GlassToggleRow(t.stExpertMode, e.prefs.expertMode, { v -> e.updatePrefs { it.copy(expertMode = v) } }) }))
    InfoText(t.stExpertModeSummary)
    if (!e.prefs.expertMode) return
    InfoText(t.stExpertHint)
    SettingsGroup(rows = listOf(
        {
            ChoiceRow(
                t.stDecoder,
                listOf(
                    DecoderMode.HARDWARE_PREFERRED to t.stDecoderHwPreferred,
                    DecoderMode.HARDWARE_ONLY to t.stDecoderHwOnly,
                    DecoderMode.SOFTWARE_PREFERRED to t.stDecoderSwPreferred,
                ),
                e.player.decoderMode,
            ) { v -> e.updatePlayer { it.copy(decoderMode = v) } }
        },
        {
            StepperRow(t.stBuffer, e.player.minBufferMs / 1000f, 5f..60f, t.stSeconds(e.player.minBufferMs / 1000), steps = 10) { v ->
                val ms = v.roundToInt() * 1000
                e.updatePlayer { it.copy(minBufferMs = ms, maxBufferMs = maxOf(it.maxBufferMs, ms + 10_000)) }
            }
        },
    ))
}

@Composable
internal fun ServicesPage(e: SettingsEnv) {
    val t = e.texts
    val secure = e.graph.secureStorage
    val osKey by secure.openSubtitlesApiKey.collectAsState(initial = null)
    val traktConfigured by secure.traktConfigured.collectAsState(initial = false)
    val traktConnected by secure.traktConnected.collectAsState(initial = false)
    var apiKey by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var clientId by remember { mutableStateOf("") }
    var clientSecret by remember { mutableStateOf("") }
    SettingsGroup(title = "OpenSubtitles", footnote = t.stOpenSubtitlesHint + " " + t.stCredentialsClearHint, rows = listOf({
        Column(Modifier.fillMaxWidth().padding(C0reTheme.spacing.l), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            Text(
                if (osKey.isNullOrBlank()) t.stOpenSubtitlesMissing else t.stOpenSubtitlesConfigured,
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GlassTextField(apiKey, { apiKey = it }, Modifier.fillMaxWidth(), label = t.stOpenSubtitlesKey)
            GlassTextField(user, { user = it }, Modifier.fillMaxWidth(), label = t.stOpenSubtitlesUser)
            GlassTextField(pass, { pass = it }, Modifier.fillMaxWidth(), label = t.stOpenSubtitlesPassword, secure = true)
            GlassButton(onClick = {
                val blank = apiKey.isBlank()
                e.scope.launch {
                    secure.setOpenSubtitles(apiKey, user, pass)
                    e.message(if (blank) t.stMsgOpenSubtitlesRemoved else t.stMsgOpenSubtitlesSaved)
                }
                apiKey = ""; user = ""; pass = ""
            }) { Text(t.stSave) }
        }
    }))
    SettingsGroup(
        title = "Trakt",
        footnote = t.stTraktSetupHint + " " + t.stCredentialsClearHint,
        rows = listOf({
            Column(Modifier.fillMaxWidth().padding(C0reTheme.spacing.l), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                Text(
                    when {
                        traktConnected -> t.stTraktConnected
                        traktConfigured -> t.stTraktConfigured
                        else -> t.stTraktMissing
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TraktLogin(e, traktConfigured, traktConnected)
                GlassTextField(clientId, { clientId = it }, Modifier.fillMaxWidth(), label = t.stTraktClientId)
                GlassTextField(clientSecret, { clientSecret = it }, Modifier.fillMaxWidth(), label = t.stTraktClientSecret, secure = true)
                GlassButton(onClick = {
                    e.scope.launch {
                        secure.setTraktClient(clientId, clientSecret)
                        e.message(t.stMsgTraktClientSaved)
                    }
                    clientId = ""; clientSecret = ""
                }) { Text(t.stTraktSaveClient) }
            }
        }),
    )
}

@Composable
internal fun StoragePage(e: SettingsEnv, dataDir: File) {
    val t = e.texts
    val platform = LocalPlatformContext.current
    val downloads = File(dataDir, "downloads")
    SettingsGroup(rows = listOf(
        {
            GlassNavRow(
                t.stOfflineDownloads, onClick = { downloads.mkdirs(); runCatching { Desktop.getDesktop().open(downloads) } },
                icon = C0reIcons.Download, trailingText = t.stDownloadsFolder,
            )
        },
        {
            GlassNavRow(t.stClearImageCache, icon = C0reIcons.Delete, onClick = {
                val loader = SingletonImageLoader.get(platform)
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
                e.message(t.stMsgImageCacheCleared)
            })
        },
        {
            GlassNavRow(t.stClearEpg, icon = C0reIcons.Epg, onClick = {
                e.scope.launch {
                    withContext(Dispatchers.IO) { e.graph.database.epgDao().deleteEndedBefore(Long.MAX_VALUE) }
                    e.message(t.stMsgEpgCleared)
                }
            })
        },
    ))
    InfoText("${t.stOfflineDownloadsSummary} · ${t.stClearImageCacheSummary} · ${t.stClearEpgSummary}")
    SettingsCard { BackupSection(e.graph, t) }
}

@Composable
internal fun AboutPage(e: SettingsEnv, dataDir: File, version: String) {
    val t = e.texts
    var showLicenses by remember { mutableStateOf(false) }
    if (showLicenses) {
        LicensesPage(e) { showLicenses = false }
        return
    }
    SettingsGroup(rows = listOf(
        { GlassInfoRow(C0reIcons.Info, t.stVersion, "C0rePlayer $version") },
        { GlassInfoRow(C0reIcons.Download, t.dataFolder, dataDir.absolutePath) },
        { GlassNavRow(t.dataFolder, icon = C0reIcons.Download, onClick = { runCatching { Desktop.getDesktop().open(dataDir) } }) },
        { GlassNavRow(t.privacy, icon = C0reIcons.Lock, onClick = { runCatching { Desktop.getDesktop().browse(URI(PRIVACY_URL)) } }) },
        { GlassNavRow(t.licenses, icon = C0reIcons.Info, onClick = { showLicenses = true }) },
    ))
    InfoText(t.aboutText)
    HelpAndChangelog(e)
    CrashReportSection(e)
}
