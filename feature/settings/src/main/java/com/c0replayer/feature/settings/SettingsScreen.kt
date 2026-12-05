package com.c0replayer.feature.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.c0replayer.feature.settings.update.LocalUpdateViewModel
import com.c0replayer.feature.settings.update.UpdateViewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.data.transfer.SourceTransfer
import com.c0replayer.core.datastore.SyncInterval
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.component.GlassSnackbarHost
import com.c0replayer.core.designsystem.component.GlassTopBar
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.glass.GlassSurface
import com.c0replayer.core.designsystem.component.GlassHeaderBar
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reTransitions
import com.c0replayer.core.model.ChannelLayout
import com.c0replayer.core.model.DecoderMode
import com.c0replayer.core.model.FrameRateMode
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.SourceConfig
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private enum class DialogKind { PIN, UNLOCK_CATEGORIES, OPEN_SUBTITLES, TRAKT, BACKUP_EXPORT_PASSWORD, BACKUP_IMPORT_PASSWORD }

/** App-/Geräteangaben für den Diagnose-Bereich (in der Route ermittelt, im Test fest vorgegeben). */
data class DiagnosticsInfo(
    val appVersion: String,
    val androidRelease: String,
    val sdkInt: Int,
    val device: String,
)

/** Aktionen der Einstellungsseiten. Standardimplementierungen sind leer (Screenshot-Tests, Vorschauen). */
interface SettingsActions {
    fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {}
    fun updatePlayer(transform: (PlayerSettings) -> PlayerSettings) {}
    fun setBackgroundSync(interval: SyncInterval, wifiOnly: Boolean) {}
    fun addSource() {}
    fun requestLocalNetwork() {}
    fun openAppSettings() {}
    fun editSource(source: SourceConfig) {}
    fun syncSource(source: SourceConfig) {}
    fun deleteSource(source: SourceConfig) {}
    fun syncAll() {}
    fun openCategoryEditor() {}
    fun openDownloads() {}
    fun openPinDialog() {}
    fun unlockCategories() {}
    fun relockCategories() {}
    fun openOpenSubtitles() {}
    fun openTrakt() {}
    fun clearImageCache() {}
    fun clearEpg() {}
    fun shareCrashReport(report: String) {}
    fun copyCrashReport(report: String) {}
    fun clearCrashReport() {}
    fun addProfile() {}
    fun editProfile(profile: Profile) {}
    fun deleteProfile(profile: Profile) {}
    fun selectProfile(profile: Profile) {}
    fun exportBackup() {}
    fun importBackup() {}
    fun shareSourceQr(source: SourceConfig) {}
    fun scanSourceQr() {}
}

@Composable
fun SettingsRoute(
    onOpenCategoryEditor: () -> Unit,
    onOpenDownloads: () -> Unit,
    appVersion: String,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val testing by viewModel.testing.collectAsStateWithLifecycle()
    val traktLogin by viewModel.traktLogin.collectAsStateWithLifecycle()
    val crashReport by viewModel.crashReport.collectAsStateWithLifecycle()
    val profilePin by viewModel.profilePinRequest.collectAsStateWithLifecycle()
    val restorePreview by viewModel.restorePreview.collectAsStateWithLifecycle()
    val backupBusy by viewModel.backupBusy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    var selected by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var editing by remember { mutableStateOf<SourceDraft?>(null) }
    var deleting by remember { mutableStateOf<SourceConfig?>(null) }
    var dialog by remember { mutableStateOf<DialogKind?>(null) }
    // Profil-Dialoge: `null` = geschlossen; `editingProfile` mit `creatingProfile` = Anlegen.
    var profileEditor by remember { mutableStateOf<Profile?>(null) }
    var creatingProfile by remember { mutableStateOf(false) }
    var deletingProfile by remember { mutableStateOf<Profile?>(null) }
    // Backup: Passwort bleibt nur bis zum Ergebnis des Datei-Dialogs im Speicher.
    var exportPassword by remember { mutableStateOf("") }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
        val password = exportPassword
        exportPassword = ""
        if (uri != null && password.isNotEmpty()) viewModel.exportBackup(uri, password.toCharArray())
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importUri = uri
            dialog = DialogKind.BACKUP_IMPORT_PASSWORD
        }
    }
    // QR-Übertragung: Quelle zum Teilen bzw. gescannter (verschlüsselter) Text, der noch einen Code braucht.
    var qrSharing by remember { mutableStateOf<SourceConfig?>(null) }
    var qrPendingText by remember { mutableStateOf<String?>(null) }
    val qrScope = rememberCoroutineScope()
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val text = result.contents
        if (text != null) {
            when (viewModel.qrKind(text)) {
                SourceTransfer.Kind.INVALID -> viewModel.reportQrMessage(R.string.settings_qr_invalid)
                SourceTransfer.Kind.PLAIN -> qrScope.launch { viewModel.importQr(text, null) }
                SourceTransfer.Kind.ENCRYPTED -> qrPendingText = text
            }
        }
    }
    val launchScan = {
        scanLauncher.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setBeepEnabled(false)
                .setOrientationLocked(false)
                .setPrompt(""),
        )
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchScan() else viewModel.reportQrMessage(R.string.settings_qr_camera_denied)
    }
    val diagnostics = remember(appVersion) {
        DiagnosticsInfo(
            appVersion = appVersion,
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            device = listOf(Build.MANUFACTURER, Build.MODEL).filter { !it.isNullOrBlank() }.joinToString(" "),
        )
    }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it.resolve(resources))
            viewModel.consumeMessage()
        }
    }

    val actions = remember(viewModel, context) {
        object : SettingsActions {
            override fun updatePreferences(transform: (UserPreferences) -> UserPreferences) = viewModel.updatePreferences(transform)
            override fun updatePlayer(transform: (PlayerSettings) -> PlayerSettings) = viewModel.updatePlayer(transform)
            override fun setBackgroundSync(interval: SyncInterval, wifiOnly: Boolean) = viewModel.setBackgroundSync(interval, wifiOnly)
            override fun addSource() { editing = SourceDraft() }
            override fun requestLocalNetwork() = viewModel.requestLocalNetwork()
            override fun openAppSettings() = viewModel.openAppSettings()
            override fun editSource(source: SourceConfig) { viewModel.loadDraft(source) { editing = it } }
            override fun syncSource(source: SourceConfig) = viewModel.sync(source.id)
            override fun deleteSource(source: SourceConfig) { deleting = source }
            override fun syncAll() = viewModel.syncAll()
            override fun openCategoryEditor() = onOpenCategoryEditor()
            override fun openDownloads() = onOpenDownloads()
            override fun openPinDialog() { dialog = DialogKind.PIN }
            override fun unlockCategories() { dialog = DialogKind.UNLOCK_CATEGORIES }
            override fun relockCategories() = viewModel.relockCategories()
            override fun openOpenSubtitles() { dialog = DialogKind.OPEN_SUBTITLES }
            override fun openTrakt() { dialog = DialogKind.TRAKT }
            override fun clearImageCache() = viewModel.clearImageCache()
            override fun clearEpg() = viewModel.clearEpg()
            override fun shareCrashReport(report: String) = shareText(context, report)
            override fun copyCrashReport(report: String) = copyText(context, report)
            override fun clearCrashReport() = viewModel.clearCrashReport()
            override fun addProfile() { creatingProfile = true; profileEditor = null }
            override fun editProfile(profile: Profile) { creatingProfile = false; profileEditor = profile }
            override fun deleteProfile(profile: Profile) { deletingProfile = profile }
            override fun selectProfile(profile: Profile) = viewModel.runProfileAction(ProfileAction.Select(profile.id))
            override fun exportBackup() { dialog = DialogKind.BACKUP_EXPORT_PASSWORD }
            override fun importBackup() { importLauncher.launch(arrayOf("*/*")) }
            override fun shareSourceQr(source: SourceConfig) { qrSharing = source }
            override fun scanSourceQr() {
                when {
                    !context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) ->
                        viewModel.reportQrMessage(R.string.settings_qr_no_camera)
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED -> launchScan()
                    else -> cameraPermission.launch(Manifest.permission.CAMERA)
                }
            }
        }
    }

    val updateViewModel: UpdateViewModel = hiltViewModel()
    CompositionLocalProvider(LocalUpdateViewModel provides updateViewModel) {
        SettingsContent(
            state = state.copy(backupBusy = backupBusy),
            diagnostics = diagnostics,
            crashReport = crashReport,
            selected = selected,
            onSelect = { selected = it },
            actions = actions,
            snackbarHost = { GlassSnackbarHost(snackbar) },
        )
    }

    editing?.let { draft ->
        SourceEditorDialog(
            initial = draft,
            testing = testing,
            onTest = viewModel::testConnection,
            onSave = {
                viewModel.saveSource(it)
                editing = null
            },
            onDismiss = { editing = null },
            expertMode = state.preferences.expertMode,
        )
    }

    if (creatingProfile || profileEditor != null) {
        val editing = profileEditor
        ProfileEditorDialog(
            initial = editing,
            onSave = { name, kids ->
                viewModel.runProfileAction(ProfileAction.Save(editing?.id, name, kids))
                creatingProfile = false
                profileEditor = null
            },
            onDismiss = { creatingProfile = false; profileEditor = null },
        )
    }
    deletingProfile?.let { profile ->
        ProfileDeleteDialog(
            profile = profile,
            onConfirm = { viewModel.runProfileAction(ProfileAction.Delete(profile.id)); deletingProfile = null },
            onDismiss = { deletingProfile = null },
        )
    }
    profilePin?.let { action ->
        ProfilePinDialog(
            onConfirm = { pin -> viewModel.runProfileAction(action, pin) },
            onDismiss = viewModel::cancelProfilePin,
        )
    }
    restorePreview?.let { summary ->
        BackupRestoreDialog(summary, pinRequired = state.isPinSet, onConfirm = viewModel::confirmRestore, onDismiss = viewModel::cancelRestore)
    }

    qrSharing?.let { source ->
        SourceQrShareDialog(
            source = source,
            onCreate = { include -> viewModel.createQrShare(source, include) },
            onDismiss = { qrSharing = null },
        )
    }
    qrPendingText?.let { text ->
        SourceQrCodeDialog(
            onConfirm = { code ->
                qrScope.launch {
                    val result = viewModel.importQr(text, code)
                    // Bei falschem Code bleibt der Dialog offen, damit der Code korrigiert werden kann.
                    if (result != SourceTransfer.DecodeResult.WrongCode) qrPendingText = null
                }
            },
            onDismiss = { qrPendingText = null },
        )
    }

    deleting?.let { source ->
        DeleteSourceDialog(
            source = source,
            onConfirm = { viewModel.deleteSource(source); deleting = null },
            onDismiss = { deleting = null },
        )
    }

    when (dialog) {
        DialogKind.PIN -> PinSettingsDialog(
            isPinSet = state.isPinSet,
            onSave = { new, current -> viewModel.setPin(new, current); dialog = null },
            onClear = { current -> viewModel.clearPin(current); dialog = null },
            onDismiss = { dialog = null },
        )
        DialogKind.UNLOCK_CATEGORIES -> ProfilePinDialog(
            title = stringResource(R.string.settings_unlock_categories_title),
            message = stringResource(R.string.settings_unlock_categories_message),
            confirmLabel = stringResource(R.string.settings_unlock_categories_confirm),
            onConfirm = { pin -> viewModel.unlockCategories(pin); dialog = null },
            onDismiss = { dialog = null },
        )
        DialogKind.OPEN_SUBTITLES -> CredentialsDialog(
            title = stringResource(R.string.settings_opensubtitles),
            hint = stringResource(R.string.settings_opensubtitles_hint),
            fields = listOf(
                stringResource(R.string.settings_opensubtitles_api_key) to true,
                stringResource(R.string.settings_opensubtitles_username) to false,
                stringResource(R.string.settings_opensubtitles_password) to true,
            ),
            onSave = { values -> viewModel.saveOpenSubtitles(values[0], values[1], values[2]); dialog = null },
            onDismiss = { dialog = null },
        )
        DialogKind.TRAKT -> TraktDialog(
            connected = state.traktConnected,
            configured = state.traktConfigured,
            login = traktLogin,
            onSaveClient = viewModel::saveTraktClient,
            onConnect = viewModel::startTraktLogin,
            onDisconnect = viewModel::disconnectTrakt,
            onDismiss = { viewModel.cancelTraktLogin(); dialog = null },
        )
        DialogKind.BACKUP_EXPORT_PASSWORD -> BackupPasswordDialog(
            title = stringResource(R.string.settings_backup_export_title),
            hint = stringResource(R.string.settings_backup_password_hint),
            confirmRepeat = true,
            onConfirm = { password ->
                exportPassword = password
                dialog = null
                exportLauncher.launch(BACKUP_FILE_NAME)
            },
            onDismiss = { dialog = null },
        )
        DialogKind.BACKUP_IMPORT_PASSWORD -> BackupPasswordDialog(
            title = stringResource(R.string.settings_backup_import_title),
            hint = stringResource(R.string.settings_backup_import_hint),
            confirmRepeat = false,
            onConfirm = { password ->
                importUri?.let { viewModel.prepareRestore(it, password.toCharArray()) }
                importUri = null
                dialog = null
            },
            onDismiss = { importUri = null; dialog = null },
        )
        null -> Unit
    }
}

private const val BACKUP_MIME_TYPE = "application/octet-stream"
private const val BACKUP_FILE_NAME = "c0replayer-backup.c0rb"

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.settings_crash_share_subject))
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(send, context.getString(R.string.settings_crash_share)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.settings_crash_report), text))
}

/**
 * Zustandslose Einstellungen: Uebersicht der Bereiche (gruppierte Glas-Sektionen), je Bereich eine Detailseite.
 * Kompakt einspaltig mit animiertem Uebergang und Zurueck (Systemgeste/Taste und Pfeil); ab
 * [SETTINGS_TWO_PANE_MIN_WIDTH_DP] dp zweispaltig (Liste links, Detail rechts).
 */
@Composable
fun SettingsContent(
    state: SettingsUiState,
    diagnostics: DiagnosticsInfo,
    crashReport: String?,
    selected: SettingsSection?,
    onSelect: (SettingsSection?) -> Unit,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
    sdkInt: Int = Build.VERSION.SDK_INT,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val twoPane = maxWidth >= SETTINGS_TWO_PANE_MIN_WIDTH_DP.dp
        val current = selected ?: if (twoPane) SettingsSection.APPEARANCE else null
        var sourceDetailId by rememberSaveable { mutableStateOf<Long?>(null) }
        val detailSource = state.sources.firstOrNull { it.id == sourceDetailId }
        LaunchedEffect(detailSource) { if (detailSource == null) sourceDetailId = null }
        val showDetail = current == SettingsSection.SOURCES && detailSource != null
        val showBack = !twoPane && current != null
        val goBack: () -> Unit = { if (showDetail) sourceDetailId = null else onSelect(null) }
        val motion = C0reTheme.motion
        BackHandler(enabled = showBack) { goBack() }
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                GlassHeaderBar(
                    title = when {
                        showBack && showDetail -> detailSource.name
                        showBack -> stringResource(current.titleRes())
                        else -> stringResource(R.string.settings_nav_label)
                    },
                    onBack = if (showBack) goBack else null,
                )
            },
            snackbarHost = snackbarHost,
        ) { padding ->
            val contentModifier = Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()
            if (twoPane) {
                Row(contentModifier) {
                    SectionList(
                        selected = current,
                        onSelect = { sourceDetailId = null; onSelect(it) },
                        appVersion = diagnostics.appVersion,
                        modifier = Modifier.width(360.dp).fillMaxHeight(),
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    AnimatedContent(
                        targetState = current ?: SettingsSection.APPEARANCE,
                        transitionSpec = { fadeIn(motion.shortFade()) togetherWith fadeOut(motion.shortFade()) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        label = "settingsDetail",
                    ) { section ->
                        SettingsPage(
                            section = section,
                            state = state,
                            diagnostics = diagnostics,
                            crashReport = crashReport,
                            actions = actions,
                            sdkInt = sdkInt,
                            showHeading = true,
                            sourceDetail = detailSource,
                            onSourceDetail = { sourceDetailId = it?.id },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            } else {
                AnimatedContent(
                    targetState = current,
                    transitionSpec = {
                        if (targetState != null) {
                            C0reTransitions.enter(motion) togetherWith C0reTransitions.exit(motion)
                        } else {
                            C0reTransitions.popEnter(motion) togetherWith C0reTransitions.popExit(motion)
                        }
                    },
                    modifier = contentModifier,
                    label = "settingsNav",
                ) { section ->
                    if (section == null) {
                        SectionList(selected = null, onSelect = onSelect, appVersion = diagnostics.appVersion, modifier = Modifier.fillMaxSize())
                    } else {
                        SettingsPage(
                            section = section,
                            state = state,
                            diagnostics = diagnostics,
                            crashReport = crashReport,
                            actions = actions,
                            sdkInt = sdkInt,
                            showHeading = false,
                            sourceDetail = detailSource,
                            onSourceDetail = { sourceDetailId = it?.id },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@StringRes
internal fun SettingsSection.titleRes(): Int = when (this) {
    SettingsSection.APPEARANCE -> R.string.settings_header_appearance
    SettingsSection.PLAYBACK -> R.string.settings_header_playback
    SettingsSection.SUBTITLES -> R.string.settings_section_subtitles
    SettingsSection.SOURCES -> R.string.settings_header_sources
    SettingsSection.EPG_SYNC -> R.string.settings_section_epg_sync
    SettingsSection.PARENTAL -> R.string.settings_header_parental
    SettingsSection.PROFILES -> R.string.settings_section_profiles
    SettingsSection.SERVICES -> R.string.settings_header_services
    SettingsSection.STORAGE -> R.string.settings_section_storage
    SettingsSection.ADVANCED -> R.string.settings_section_advanced
    SettingsSection.ABOUT -> R.string.settings_section_about
}

internal fun SettingsSection.icon(): ImageVector = when (this) {
    SettingsSection.APPEARANCE -> Icons.Rounded.Palette
    SettingsSection.PLAYBACK -> C0reIcons.Play
    SettingsSection.SUBTITLES -> C0reIcons.Subtitles
    SettingsSection.SOURCES -> C0reIcons.LiveTv
    SettingsSection.EPG_SYNC -> C0reIcons.Epg
    SettingsSection.PARENTAL -> C0reIcons.Lock
    SettingsSection.PROFILES -> C0reIcons.Profile
    SettingsSection.SERVICES -> C0reIcons.Cast
    SettingsSection.STORAGE -> C0reIcons.Download
    SettingsSection.ADVANCED -> C0reIcons.Settings
    SettingsSection.ABOUT -> C0reIcons.Info
}

@Composable
private fun SettingsPage(
    section: SettingsSection,
    state: SettingsUiState,
    diagnostics: DiagnosticsInfo,
    crashReport: String?,
    actions: SettingsActions,
    sdkInt: Int,
    showHeading: Boolean,
    sourceDetail: SourceConfig?,
    onSourceDetail: (SourceConfig?) -> Unit,
    modifier: Modifier,
) {
    if (section == SettingsSection.SOURCES && sourceDetail != null) {
        SourceDetailPage(
            source = sourceDetail,
            status = state.syncStatus,
            actions = actions,
            onBack = if (showHeading) ({ onSourceDetail(null) }) else null,
            modifier = modifier,
        )
        return
    }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    if (section == SettingsSection.PLAYBACK && showDiagnostics) {
        DeviceDiagnosticsPage(diagnostics.appVersion, onBack = { showDiagnostics = false }, modifier = modifier)
        return
    }
    val keys = visibleSettings(section, state.preferences, state.sources.size, sdkInt, state.isPinSet)
    val groups = remember(keys) { settingGroups(keys) }
    LazyColumn(modifier, contentPadding = PaddingValues(top = C0reTheme.spacing.s, bottom = C0reTheme.spacing.xxl)) {
        if (showHeading) {
            item(key = "heading") {
                Text(
                    stringResource(section.titleRes()),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier
                        .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s)
                        .semantics { heading() },
                )
            }
        }
        groups.forEach { group -> groupItems(group, state, diagnostics, crashReport, actions, onSourceDetail) }
        if (section == SettingsSection.ABOUT) helpAndChangelogItems()
        if (section == SettingsSection.PLAYBACK) {
            item(key = "device-diagnostics") {
                GlassGroup(
                    rows = listOf({
                        ClickRow(stringResource(R.string.settings_diag_title), stringResource(R.string.settings_diag_summary), C0reIcons.Info) { showDiagnostics = true }
                    }),
                )
            }
        }
    }
}

private fun LazyListScope.groupItems(
    group: List<SettingKey>,
    state: SettingsUiState,
    diagnostics: DiagnosticsInfo,
    crashReport: String?,
    actions: SettingsActions,
    onSourceDetail: (SourceConfig?) -> Unit,
) {
    val first = group.first()
    when (first) {
        SettingKey.SOURCE_LIST -> {
            if (state.sources.isEmpty()) {
                item(key = first.name) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        EmptyState(
                            title = stringResource(R.string.settings_no_sources),
                            message = stringResource(R.string.settings_no_sources_summary),
                            icon = C0reIcons.LiveTv,
                        )
                    }
                }
            }
            item(key = "source-qr-scan") {
                GlassGroup(
                    rows = listOf({
                        ClickRow(stringResource(R.string.settings_qr_scan), stringResource(R.string.settings_qr_scan_summary), C0reIcons.Qr, actions::scanSourceQr)
                    }),
                )
            }
            state.localNetworkGranted?.let { granted ->
                item(key = "local-network") {
                    GlassGroup(
                        rows = listOf({
                            ClickRow(
                                stringResource(if (granted) com.c0replayer.core.common.R.string.local_network_status_allowed else com.c0replayer.core.common.R.string.local_network_status_denied),
                                stringResource(if (granted) com.c0replayer.core.common.R.string.local_network_status_summary_allowed else com.c0replayer.core.common.R.string.local_network_status_summary_denied),
                                C0reIcons.LiveTv,
                                if (granted) actions::openAppSettings else actions::requestLocalNetwork,
                            )
                        }),
                    )
                }
            }
            if (state.sources.isNotEmpty()) {
                item(key = "source-list") { SourceListSection(state.sources, onOpen = { onSourceDetail(it) }) }
            }
        }
        SettingKey.PROFILE_LIST -> item(key = first.name) {
            GlassGroup(
                rows = state.profiles.map<Profile, @Composable () -> Unit> { profile ->
                    {
                        ProfileRow(
                            profile = profile,
                            active = profile.id == state.activeProfileId,
                            onSelect = { actions.selectProfile(profile) },
                            onEdit = { actions.editProfile(profile) },
                            onDelete = { actions.deleteProfile(profile) },
                        )
                    }
                },
            )
        }
        else -> item(key = "group-${first.name}") {
            GlassGroup(
                rows = group.map<SettingKey, @Composable () -> Unit> { key ->
                    { SettingEntry(key, state, diagnostics, crashReport, actions) }
                },
            )
        }
    }
}

@Composable
private fun SettingEntry(
    key: SettingKey,
    state: SettingsUiState,
    diagnostics: DiagnosticsInfo,
    crashReport: String?,
    actions: SettingsActions,
) {
    val prefs = state.preferences
    val player = prefs.player
    when (key) {
        SettingKey.THEME -> ThemeTiles(
            title = stringResource(R.string.settings_theme),
            mode = prefs.themeMode,
            oled = prefs.oledBlack,
            onSelect = { mode, oled -> actions.updatePreferences { it.copy(themeMode = mode, oledBlack = oled ?: it.oledBlack) } },
        )
        SettingKey.DYNAMIC_COLOR -> ToggleRow(stringResource(R.string.settings_dynamic_color), stringResource(R.string.settings_dynamic_color_summary), prefs.dynamicColor) { v ->
            actions.updatePreferences { it.copy(dynamicColor = v) }
        }
        SettingKey.OLED_BLACK -> ToggleRow(stringResource(R.string.settings_oled_black), stringResource(R.string.settings_oled_black_summary), prefs.oledBlack) { v ->
            actions.updatePreferences { it.copy(oledBlack = v) }
        }
        SettingKey.GLASS_EFFECTS -> ToggleRow(stringResource(R.string.settings_glass), stringResource(R.string.settings_glass_summary), prefs.glassEffects) { v ->
            actions.updatePreferences { it.copy(glassEffects = v) }
        }
        SettingKey.AUTO_PIP -> ToggleRow(stringResource(R.string.settings_auto_pip), stringResource(R.string.settings_auto_pip_summary), player.autoEnterPip) { v ->
            actions.updatePlayer { it.copy(autoEnterPip = v) }
        }
        SettingKey.BACKGROUND_PLAYBACK -> ToggleRow(stringResource(R.string.settings_background_playback), stringResource(R.string.settings_background_playback_summary), player.backgroundPlayback) { v ->
            actions.updatePlayer { it.copy(backgroundPlayback = v) }
        }
        SettingKey.SEEK_STEP -> SliderRow(
            stringResource(R.string.settings_seek_step), player.seekIncrementMs / 1000f, 5f..60f,
            stringResource(R.string.settings_value_seconds, player.seekIncrementMs / 1000), steps = 10,
        ) { v -> actions.updatePlayer { it.copy(seekIncrementMs = v.roundToInt() * 1000) } }
        SettingKey.PREFERRED_AUDIO -> LanguageRow(stringResource(R.string.settings_preferred_audio), player.preferredAudioLanguage) { v ->
            actions.updatePlayer { it.copy(preferredAudioLanguage = v) }
        }
        SettingKey.SMART_RECONNECT -> ToggleRow(stringResource(R.string.settings_smart_reconnect), stringResource(R.string.settings_smart_reconnect_summary), player.smartReconnect) { v ->
            actions.updatePlayer { it.copy(smartReconnect = v) }
        }
        SettingKey.NIGHT_MODE -> ToggleRow(stringResource(R.string.settings_night_mode), stringResource(R.string.settings_night_mode_summary), player.nightMode) { v ->
            actions.updatePlayer { it.copy(nightMode = v) }
        }
        SettingKey.LOUDNESS_NORMALIZATION -> ToggleRow(stringResource(R.string.settings_loudness), stringResource(R.string.settings_loudness_summary), player.loudnessNormalization) { v ->
            actions.updatePlayer { it.copy(loudnessNormalization = v) }
        }
        SettingKey.DIALOG_BOOST -> ToggleRow(stringResource(R.string.settings_dialog_boost), stringResource(R.string.settings_dialog_boost_summary), player.dialogBoost) { v ->
            actions.updatePlayer { it.copy(dialogBoost = v) }
        }
        SettingKey.CHANNEL_LAYOUT -> ChoiceRow(
            title = stringResource(R.string.settings_channel_layout),
            options = listOf(
                ChannelLayout.AUTO to stringResource(R.string.settings_channel_layout_auto),
                ChannelLayout.STEREO to stringResource(R.string.settings_channel_layout_stereo),
            ),
            selected = player.channelLayout,
            onSelect = { v -> actions.updatePlayer { it.copy(channelLayout = v) } },
        )
        SettingKey.FORCED_SUBTITLES -> ToggleRow(stringResource(R.string.settings_forced_subtitles), stringResource(R.string.settings_forced_subtitles_summary), player.forcedSubtitlesOnly) { v ->
            actions.updatePlayer { it.copy(forcedSubtitlesOnly = v) }
        }
        SettingKey.SUBTITLE_POSITION -> SliderRow(
            stringResource(R.string.settings_subtitle_position), player.subtitleStyle.bottomPaddingFraction, 0f..0.5f,
            stringResource(R.string.settings_value_percent, (player.subtitleStyle.bottomPaddingFraction * 100).roundToInt()), steps = 24,
        ) { v -> actions.updatePlayer { it.copy(subtitleStyle = it.subtitleStyle.copy(bottomPaddingFraction = (v * 50).roundToInt() / 50f)) } }
        SettingKey.EXTERNAL_PLAYER_OFFER -> ToggleRow(stringResource(R.string.settings_external_offer), stringResource(R.string.settings_external_offer_summary), player.offerExternalPlayerOnError) { v ->
            actions.updatePlayer { it.copy(offerExternalPlayerOnError = v) }
        }
        SettingKey.DEFAULT_USER_AGENT -> Column {
            UserAgentPicker(
                rawValue = com.c0replayer.core.model.UserAgents.format(prefs.defaultUserAgents),
                onRawChange = { raw -> actions.updatePreferences { it.copy(defaultUserAgents = com.c0replayer.core.model.UserAgents.parse(raw)) } },
                title = stringResource(R.string.settings_default_user_agent),
                modifier = Modifier.padding(horizontal = C0reTheme.spacing.l),
            )
            InfoText(stringResource(R.string.settings_default_user_agent_summary), Modifier.padding(C0reTheme.spacing.l))
        }
        SettingKey.SUBTITLES_ENABLED -> ToggleRow(stringResource(R.string.settings_subtitles_enabled), stringResource(R.string.settings_subtitles_enabled_summary), player.subtitlesEnabled) { v ->
            actions.updatePlayer { it.copy(subtitlesEnabled = v) }
        }
        SettingKey.PREFERRED_SUBTITLES -> LanguageRow(stringResource(R.string.settings_preferred_subtitles), player.preferredSubtitleLanguage) { v ->
            actions.updatePlayer { it.copy(preferredSubtitleLanguage = v) }
        }
        SettingKey.SUBTITLE_SIZE -> SliderRow(
            stringResource(R.string.settings_subtitle_size), player.subtitleStyle.textSizeScale, 0.5f..2f,
            stringResource(R.string.settings_value_percent, (player.subtitleStyle.textSizeScale * 100).roundToInt()), steps = 14,
        ) { v -> actions.updatePlayer { it.copy(subtitleStyle = it.subtitleStyle.copy(textSizeScale = (v * 10).roundToInt() / 10f)) } }
        SettingKey.SUBTITLE_BACKGROUND -> ChoiceRow(
            title = stringResource(R.string.settings_subtitle_background),
            options = SubtitleBackground.entries.map { it to stringResource(it.labelRes) },
            selected = SubtitleBackground.of(player.subtitleStyle.backgroundColor),
            onSelect = { bg -> actions.updatePlayer { it.copy(subtitleStyle = it.subtitleStyle.copy(backgroundColor = bg.applyTo(it.subtitleStyle.backgroundColor))) } },
        )
        SettingKey.SUBTITLE_OUTLINE -> ToggleRow(stringResource(R.string.settings_subtitle_outline), stringResource(R.string.settings_subtitle_outline_summary), player.subtitleStyle.edgeOutline) { v ->
            actions.updatePlayer { it.copy(subtitleStyle = it.subtitleStyle.copy(edgeOutline = v)) }
        }
        SettingKey.ADD_SOURCE -> ClickRow(stringResource(R.string.settings_add_source), stringResource(R.string.settings_add_source_types), C0reIcons.Add, actions::addSource)
        SettingKey.SYNC_ALL -> ClickRow(stringResource(R.string.settings_sync_all), null, C0reIcons.Refresh, actions::syncAll)
        SettingKey.MANAGE_CATEGORIES -> ClickRow(stringResource(R.string.settings_manage_categories), stringResource(R.string.settings_manage_categories_summary), C0reIcons.Category, actions::openCategoryEditor)
        SettingKey.BACKGROUND_SYNC -> ChoiceRow(
            title = stringResource(R.string.settings_background_sync),
            options = listOf(
                SyncInterval.OFF to stringResource(R.string.settings_sync_off),
                SyncInterval.H6 to pluralStringResource(R.plurals.settings_sync_every_hours, 6, 6),
                SyncInterval.H12 to pluralStringResource(R.plurals.settings_sync_every_hours, 12, 12),
                SyncInterval.H24 to pluralStringResource(R.plurals.settings_sync_every_hours, 24, 24),
            ),
            selected = prefs.backgroundSync,
            onSelect = { interval -> actions.setBackgroundSync(interval, prefs.syncWifiOnly) },
        )
        SettingKey.WIFI_ONLY -> ToggleRow(stringResource(R.string.settings_wifi_only), stringResource(R.string.settings_wifi_only_summary), prefs.syncWifiOnly) { v ->
            actions.setBackgroundSync(prefs.backgroundSync, v)
        }
        SettingKey.EPG_OFFSET -> SliderRow(
            stringResource(R.string.settings_epg_offset), player.epgGlobalOffsetMinutes.toFloat(), -180f..180f,
            stringResource(R.string.settings_value_minutes, player.epgGlobalOffsetMinutes), steps = 23,
        ) { v -> actions.updatePlayer { it.copy(epgGlobalOffsetMinutes = (v / 15f).roundToInt() * 15) } }
        SettingKey.EPG_KEEP -> SliderRow(
            stringResource(R.string.settings_epg_keep), prefs.epgDaysToKeep.toFloat(), 1f..14f,
            pluralStringResource(R.plurals.settings_value_days, prefs.epgDaysToKeep, prefs.epgDaysToKeep), steps = 12,
        ) { v -> actions.updatePreferences { it.copy(epgDaysToKeep = v.roundToInt()) } }
        SettingKey.REMINDERS -> ToggleRow(stringResource(R.string.settings_reminders), stringResource(R.string.settings_reminders_summary), prefs.remindersEnabled) { v ->
            actions.updatePreferences { it.copy(remindersEnabled = v) }
        }
        SettingKey.REMINDER_LEAD -> SliderRow(
            stringResource(R.string.settings_reminder_lead), prefs.reminderLeadMinutes.toFloat(), 0f..30f,
            stringResource(R.string.settings_value_minutes, prefs.reminderLeadMinutes), steps = 5,
        ) { v -> actions.updatePreferences { it.copy(reminderLeadMinutes = (v / 5f).roundToInt() * 5) } }
        SettingKey.PARENTAL_PIN -> ClickRow(
            stringResource(if (state.isPinSet) R.string.settings_pin_change_or_remove else R.string.settings_pin_set),
            stringResource(if (state.isPinSet) R.string.settings_pin_active else R.string.settings_pin_summary),
            C0reIcons.Lock,
            actions::openPinDialog,
        )
        SettingKey.HIDE_LOCKED_CATEGORIES -> ToggleRow(
            stringResource(R.string.settings_hide_locked_categories),
            stringResource(R.string.settings_hide_locked_categories_summary),
            prefs.hideLockedCategories,
        ) { v -> actions.updatePreferences { it.copy(hideLockedCategories = v) } }
        SettingKey.UNLOCK_LOCKED_CATEGORIES -> ClickRow(
            stringResource(if (state.categoriesUnlocked) R.string.settings_relock_categories else R.string.settings_unlock_categories),
            stringResource(R.string.settings_locked_hidden_hint),
            C0reIcons.Lock,
            if (state.categoriesUnlocked) actions::relockCategories else actions::unlockCategories,
        )
        SettingKey.OPENSUBTITLES -> ClickRow(
            stringResource(R.string.settings_opensubtitles),
            stringResource(if (state.openSubtitlesConfigured) R.string.settings_opensubtitles_configured else R.string.settings_opensubtitles_missing),
            C0reIcons.Subtitles,
            actions::openOpenSubtitles,
        )
        SettingKey.TRAKT -> ClickRow(
            stringResource(R.string.settings_trakt),
            stringResource(
                when {
                    state.traktConnected -> R.string.settings_trakt_connected
                    state.traktConfigured -> R.string.settings_trakt_configured
                    else -> R.string.settings_trakt_missing
                },
            ),
            C0reIcons.Cast,
            actions::openTrakt,
        )
        SettingKey.DOWNLOADS -> ClickRow(stringResource(R.string.settings_offline_downloads), stringResource(R.string.settings_offline_downloads_summary), C0reIcons.Download, actions::openDownloads)
        SettingKey.CLEAR_IMAGE_CACHE -> ClickRow(stringResource(R.string.settings_clear_image_cache), stringResource(R.string.settings_clear_image_cache_summary), C0reIcons.Delete, actions::clearImageCache)
        SettingKey.CLEAR_EPG -> ClickRow(stringResource(R.string.settings_clear_epg), stringResource(R.string.settings_clear_epg_summary), C0reIcons.Delete, actions::clearEpg)
        SettingKey.EXPERT_MODE -> Column {
            ToggleRow(stringResource(R.string.settings_expert_mode), stringResource(R.string.settings_expert_mode_summary), prefs.expertMode) { v ->
                actions.updatePreferences { it.copy(expertMode = v) }
            }
            if (!prefs.expertMode) InfoText(stringResource(R.string.settings_expert_hint), Modifier.padding(bottom = C0reTheme.spacing.s))
        }
        SettingKey.DECODER -> ChoiceRow(
            title = stringResource(R.string.settings_decoder),
            options = listOf(
                DecoderMode.HARDWARE_PREFERRED to stringResource(R.string.settings_decoder_hw_preferred),
                DecoderMode.HARDWARE_ONLY to stringResource(R.string.settings_decoder_hw_only),
                DecoderMode.SOFTWARE_PREFERRED to stringResource(R.string.settings_decoder_sw_preferred),
            ),
            selected = player.decoderMode,
            onSelect = { mode -> actions.updatePlayer { it.copy(decoderMode = mode) } },
        )
        SettingKey.BUFFER -> SliderRow(
            stringResource(R.string.settings_buffer), player.minBufferMs / 1000f, 5f..60f,
            stringResource(R.string.settings_value_seconds, player.minBufferMs / 1000), steps = 10,
        ) { v -> actions.updatePlayer { it.copy(minBufferMs = v.roundToInt() * 1000, maxBufferMs = maxOf(it.maxBufferMs, v.roundToInt() * 1000 + 10_000)) } }
        SettingKey.TUNNELING -> ToggleRow(stringResource(R.string.settings_tunneling), stringResource(R.string.settings_tunneling_summary), player.tunneling) { v ->
            actions.updatePlayer { it.copy(tunneling = v) }
        }
        SettingKey.FRAME_RATE -> ChoiceRow(
            title = stringResource(R.string.settings_frame_rate),
            options = listOf(
                FrameRateMode.OFF to stringResource(R.string.settings_frame_rate_off),
                FrameRateMode.SEAMLESS to stringResource(R.string.settings_frame_rate_seamless),
                FrameRateMode.ALWAYS to stringResource(R.string.settings_frame_rate_always),
            ),
            selected = player.frameRateMode,
            onSelect = { mode -> actions.updatePlayer { it.copy(frameRateMode = mode) } },
        )
        SettingKey.MAX_RECONNECTS -> SliderRow(
            stringResource(R.string.settings_max_reconnects), player.maxReconnectAttempts.toFloat(), 1f..20f,
            "${player.maxReconnectAttempts}", steps = 18,
        ) { v -> actions.updatePlayer { it.copy(maxReconnectAttempts = v.roundToInt()) } }
        SettingKey.APP_INFO -> InfoRow(stringResource(R.string.settings_diag_app_version), diagnostics.appVersion.ifBlank { "-" })
        SettingKey.DEVICE_INFO -> Column {
            InfoRow(stringResource(R.string.settings_diag_android), stringResource(R.string.settings_diag_android_value, diagnostics.androidRelease, diagnostics.sdkInt))
            GroupDivider()
            InfoRow(stringResource(R.string.settings_diag_device), diagnostics.device)
        }
        SettingKey.CRASH_REPORT -> CrashReportItem(crashReport, actions)
        SettingKey.ABOUT_TEXT -> InfoRow(stringResource(R.string.settings_about_version, diagnostics.appVersion), stringResource(R.string.settings_about_text))
        SettingKey.SOURCE_LIST, SettingKey.PROFILE_LIST -> Unit
        SettingKey.ADD_PROFILE -> ClickRow(stringResource(R.string.settings_profile_add), stringResource(R.string.settings_profile_add_summary), C0reIcons.Add, actions::addProfile)
        SettingKey.BACKUP_EXPORT -> ClickRow(stringResource(R.string.settings_backup_export), stringResource(if (state.backupBusy) R.string.settings_backup_busy else R.string.settings_backup_export_summary), Icons.Rounded.Upload, actions::exportBackup)
        SettingKey.BACKUP_IMPORT -> ClickRow(stringResource(R.string.settings_backup_import), stringResource(if (state.backupBusy) R.string.settings_backup_busy else R.string.settings_backup_import_summary), C0reIcons.Download, actions::importBackup)
    }
}

/** Untertitel-Hintergrund als drei verstaendliche Stufen statt freier Alpha-Werte (Farbe bleibt erhalten). */
internal enum class SubtitleBackground(val alpha: Long, @StringRes val labelRes: Int) {
    NONE(0x00, R.string.settings_subtitle_background_none),
    SEMI(0x80, R.string.settings_subtitle_background_semi),
    SOLID(0xFF, R.string.settings_subtitle_background_solid),
    ;

    fun applyTo(color: Long): Long = (alpha shl 24) or (color and 0x00FFFFFFL)

    companion object {
        fun of(color: Long): SubtitleBackground {
            val alpha = (color ushr 24) and 0xFF
            return when {
                alpha == 0L -> NONE
                alpha < 0xC0 -> SEMI
                else -> SOLID
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CrashReportItem(report: String?, actions: SettingsActions) {
    Column(Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m)) {
        Text(stringResource(R.string.settings_crash_report), style = MaterialTheme.typography.titleMedium)
        if (report == null) {
            Text(stringResource(R.string.settings_crash_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(
                report.lineSequence().take(CRASH_PREVIEW_LINES).joinToString("\n"),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = CRASH_PREVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = C0reTheme.spacing.s),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                GlassButton(onClick = { actions.shareCrashReport(report) }, style = GlassButtonStyle.Secondary, leadingIcon = Icons.Outlined.Share) {
                    Text(stringResource(R.string.settings_crash_share))
                }
                GlassButton(onClick = { actions.copyCrashReport(report) }, style = GlassButtonStyle.Secondary, leadingIcon = Icons.Outlined.ContentCopy) {
                    Text(stringResource(R.string.settings_crash_copy))
                }
                GlassButton(onClick = actions::clearCrashReport, style = GlassButtonStyle.Secondary, leadingIcon = Icons.Outlined.DeleteOutline) {
                    Text(stringResource(R.string.settings_crash_delete))
                }
            }
        }
        InfoText(stringResource(R.string.settings_crash_hint), Modifier.padding(top = C0reTheme.spacing.s))
    }
}

private const val CRASH_PREVIEW_LINES = 6
