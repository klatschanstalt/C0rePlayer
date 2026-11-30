package com.c0replayer.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import kotlinx.coroutines.launch
import com.journeyapps.barcodescanner.ScanOptions
import com.journeyapps.barcodescanner.ScanContract
import com.c0replayer.core.data.transfer.SourceTransfer
import androidx.core.content.ContextCompat
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.QrCode2
import android.content.pm.PackageManager
import android.Manifest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.core.data.sync.SyncPhase
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.data.trakt.TraktLoginState
import com.c0replayer.core.datastore.SyncInterval
import com.c0replayer.core.datastore.ThemeMode
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.DecoderMode
import com.c0replayer.core.model.FrameRateMode
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.SourceConfig
import java.time.format.FormatStyle
import kotlin.math.roundToInt

private enum class DialogKind { PIN, OPEN_SUBTITLES, TRAKT, BACKUP_EXPORT_PASSWORD, BACKUP_IMPORT_PASSWORD }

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
    fun editSource(source: SourceConfig) {}
    fun syncSource(source: SourceConfig) {}
    fun deleteSource(source: SourceConfig) {}
    fun syncAll() {}
    fun openCategoryEditor() {}
    fun openDownloads() {}
    fun openPinDialog() {}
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
            override fun editSource(source: SourceConfig) { editing = viewModel.draftFor(source) }
            override fun syncSource(source: SourceConfig) = viewModel.sync(source.id)
            override fun deleteSource(source: SourceConfig) { deleting = source }
            override fun syncAll() = viewModel.syncAll()
            override fun openCategoryEditor() = onOpenCategoryEditor()
            override fun openDownloads() = onOpenDownloads()
            override fun openPinDialog() { dialog = DialogKind.PIN }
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

    SettingsContent(
        state = state.copy(backupBusy = backupBusy),
        diagnostics = diagnostics,
        crashReport = crashReport,
        selected = selected,
        onSelect = { selected = it },
        actions = actions,
        snackbarHost = { SnackbarHost(snackbar) },
    )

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
        BackupRestoreDialog(summary, onConfirm = viewModel::confirmRestore, onDismiss = viewModel::cancelRestore)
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
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.settings_delete_source_title)) },
            text = { Text(stringResource(R.string.settings_delete_source_message, source.name)) },
            confirmButton = { TextButton(onClick = { viewModel.deleteSource(source); deleting = null }) { Text(stringResource(R.string.settings_remove)) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.settings_cancel)) } },
        )
    }

    when (dialog) {
        DialogKind.PIN -> PinSettingsDialog(
            isPinSet = state.isPinSet,
            onSave = { new, current -> viewModel.setPin(new, current); dialog = null },
            onClear = { current -> viewModel.clearPin(current); dialog = null },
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
 * Zustandslose Einstellungen: Übersicht der Bereiche, je Bereich eine Unterseite. Kompakt einspaltig mit
 * Zurück (Systemgeste/Taste und Pfeil); ab [SETTINGS_TWO_PANE_MIN_WIDTH_DP] dp zweispaltig.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
        val showBack = !twoPane && current != null
        BackHandler(enabled = showBack) { onSelect(null) }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(if (showBack && current != null) current.titleRes() else R.string.settings_nav_label)) },
                    navigationIcon = {
                        if (showBack) {
                            IconButton(onClick = { onSelect(null) }, modifier = Modifier.c0reFocusIndication(shape = MaterialTheme.shapes.extraLarge)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                            }
                        }
                    },
                )
            },
            snackbarHost = snackbarHost,
        ) { padding ->
            val contentModifier = Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()
            when {
                twoPane -> Row(contentModifier) {
                    SectionList(
                        selected = current,
                        onSelect = onSelect,
                        modifier = Modifier.width(360.dp).fillMaxHeight(),
                    )
                    VerticalDivider()
                    SettingsPage(
                        section = current ?: SettingsSection.APPEARANCE,
                        state = state,
                        diagnostics = diagnostics,
                        crashReport = crashReport,
                        actions = actions,
                        sdkInt = sdkInt,
                        showHeading = true,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                current == null -> SectionList(selected = null, onSelect = onSelect, modifier = contentModifier)
                else -> SettingsPage(
                    section = current,
                    state = state,
                    diagnostics = diagnostics,
                    crashReport = crashReport,
                    actions = actions,
                    sdkInt = sdkInt,
                    showHeading = false,
                    modifier = contentModifier,
                )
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

@StringRes
private fun SettingsSection.summaryRes(): Int = when (this) {
    SettingsSection.APPEARANCE -> R.string.settings_section_appearance_summary
    SettingsSection.PLAYBACK -> R.string.settings_section_playback_summary
    SettingsSection.SUBTITLES -> R.string.settings_section_subtitles_summary
    SettingsSection.SOURCES -> R.string.settings_section_sources_summary
    SettingsSection.EPG_SYNC -> R.string.settings_section_epg_sync_summary
    SettingsSection.PARENTAL -> R.string.settings_section_parental_summary
    SettingsSection.PROFILES -> R.string.settings_section_profiles_summary
    SettingsSection.SERVICES -> R.string.settings_section_services_summary
    SettingsSection.STORAGE -> R.string.settings_section_storage_summary
    SettingsSection.ADVANCED -> R.string.settings_section_advanced_summary
    SettingsSection.ABOUT -> R.string.settings_section_about_summary
}

private fun SettingsSection.icon(): ImageVector = when (this) {
    SettingsSection.APPEARANCE -> Icons.Outlined.Palette
    SettingsSection.PLAYBACK -> Icons.Outlined.PlayCircle
    SettingsSection.SUBTITLES -> Icons.Outlined.Subtitles
    SettingsSection.SOURCES -> Icons.Outlined.Dns
    SettingsSection.EPG_SYNC -> Icons.Outlined.Update
    SettingsSection.PARENTAL -> Icons.Outlined.Shield
    SettingsSection.PROFILES -> Icons.Outlined.Person
    SettingsSection.SERVICES -> Icons.Outlined.Extension
    SettingsSection.STORAGE -> Icons.Outlined.Storage
    SettingsSection.ADVANCED -> Icons.Outlined.Tune
    SettingsSection.ABOUT -> Icons.Outlined.Info
}

@Composable
private fun SectionList(selected: SettingsSection?, onSelect: (SettingsSection) -> Unit, modifier: Modifier) {
    val startFocus = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    // Startfokus nur bei D-Pad/Tastatur, damit Touch-Geräte keinen Fokusrahmen zeigen.
    LaunchedEffect(Unit) {
        if (inputMode == InputMode.Keyboard) runCatching { startFocus.requestFocus() }
    }
    val shape = MaterialTheme.shapes.large
    LazyColumn(modifier, contentPadding = PaddingValues(vertical = C0reTheme.spacing.s)) {
        itemsIndexed(SettingsSection.entries, key = { _, section -> section.name }) { index, section ->
            val isSelected = section == selected
            val focusTarget = if (selected == null) index == 0 else isSelected
            ListItem(
                headlineContent = { Text(stringResource(section.titleRes()), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                supportingContent = { Text(stringResource(section.summaryRes()), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                leadingContent = { Icon(section.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                colors = if (isSelected) {
                    ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                } else {
                    ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0f))
                },
                modifier = Modifier
                    .padding(horizontal = C0reTheme.spacing.s, vertical = C0reTheme.spacing.xxs)
                    .then(if (focusTarget) Modifier.focusRequester(startFocus) else Modifier)
                    .c0reFocusIndication(shape = shape, focusedScale = 1.02f)
                    .clip(shape)
                    .clickable(role = Role.Button) { onSelect(section) }
                    .semantics { this.selected = isSelected },
            )
        }
    }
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
    modifier: Modifier,
) {
    val keys = visibleSettings(section, state.preferences, state.sources.size, sdkInt)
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
        keys.forEach { key -> settingItem(key, state, diagnostics, crashReport, actions) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.settingItem(
    key: SettingKey,
    state: SettingsUiState,
    diagnostics: DiagnosticsInfo,
    crashReport: String?,
    actions: SettingsActions,
) {
    val prefs = state.preferences
    val player = prefs.player
    if (key == SettingKey.SOURCE_LIST) {
        if (state.sources.isEmpty()) {
            item(key = key.name) { InfoRow(stringResource(R.string.settings_no_sources), stringResource(R.string.settings_no_sources_summary)) }
        }
        item(key = "source-qr-scan") {
            Clickable(stringResource(R.string.settings_qr_scan), stringResource(R.string.settings_qr_scan_summary), Icons.Filled.QrCodeScanner, actions::scanSourceQr)
        }
        items(state.sources, key = { "source-${it.id}" }) { source ->
            SourceRow(
                source = source,
                status = state.syncStatus,
                onEdit = { actions.editSource(source) },
                onSync = { actions.syncSource(source) },
                onShare = { actions.shareSourceQr(source) },
                onDelete = { actions.deleteSource(source) },
            )
        }
        return
    }
    if (key == SettingKey.PROFILE_LIST) {
        items(state.profiles, key = { "profile-${it.id}" }) { profile ->
            ProfileRow(
                profile = profile,
                active = profile.id == state.activeProfileId,
                onSelect = { actions.selectProfile(profile) },
                onEdit = { actions.editProfile(profile) },
                onDelete = { actions.deleteProfile(profile) },
            )
        }
        return
    }
    item(key = key.name) {
        when (key) {
            SettingKey.THEME -> Choice(
                title = stringResource(R.string.settings_theme),
                options = listOf(
                    ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                    ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                    ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                ),
                selected = prefs.themeMode,
                onSelect = { mode -> actions.updatePreferences { it.copy(themeMode = mode) } },
            )
            SettingKey.DYNAMIC_COLOR -> Toggle(stringResource(R.string.settings_dynamic_color), stringResource(R.string.settings_dynamic_color_summary), prefs.dynamicColor) { v ->
                actions.updatePreferences { it.copy(dynamicColor = v) }
            }
            SettingKey.OLED_BLACK -> Toggle(stringResource(R.string.settings_oled_black), stringResource(R.string.settings_oled_black_summary), prefs.oledBlack) { v ->
                actions.updatePreferences { it.copy(oledBlack = v) }
            }
            SettingKey.GLASS_EFFECTS -> Toggle(stringResource(R.string.settings_glass), stringResource(R.string.settings_glass_summary), prefs.glassEffects) { v ->
                actions.updatePreferences { it.copy(glassEffects = v) }
            }
            SettingKey.AUTO_PIP -> Toggle(stringResource(R.string.settings_auto_pip), stringResource(R.string.settings_auto_pip_summary), player.autoEnterPip) { v ->
                actions.updatePlayer { it.copy(autoEnterPip = v) }
            }
            SettingKey.BACKGROUND_PLAYBACK -> Toggle(stringResource(R.string.settings_background_playback), stringResource(R.string.settings_background_playback_summary), player.backgroundPlayback) { v ->
                actions.updatePlayer { it.copy(backgroundPlayback = v) }
            }
            SettingKey.SEEK_STEP -> SliderSetting(
                stringResource(R.string.settings_seek_step), player.seekIncrementMs / 1000f, 5f..60f,
                stringResource(R.string.settings_value_seconds, player.seekIncrementMs / 1000), steps = 10,
            ) { v -> actions.updatePlayer { it.copy(seekIncrementMs = v.roundToInt() * 1000) } }
            SettingKey.PREFERRED_AUDIO -> LanguageField(stringResource(R.string.settings_preferred_audio), player.preferredAudioLanguage) { v ->
                actions.updatePlayer { it.copy(preferredAudioLanguage = v) }
            }
            SettingKey.SMART_RECONNECT -> Toggle(stringResource(R.string.settings_smart_reconnect), stringResource(R.string.settings_smart_reconnect_summary), player.smartReconnect) { v ->
                actions.updatePlayer { it.copy(smartReconnect = v) }
            }
            SettingKey.NIGHT_MODE -> Toggle(stringResource(R.string.settings_night_mode), stringResource(R.string.settings_night_mode_summary), player.nightMode) { v ->
                actions.updatePlayer { it.copy(nightMode = v) }
            }
            SettingKey.SUBTITLES_ENABLED -> Toggle(stringResource(R.string.settings_subtitles_enabled), stringResource(R.string.settings_subtitles_enabled_summary), player.subtitlesEnabled) { v ->
                actions.updatePlayer { it.copy(subtitlesEnabled = v) }
            }
            SettingKey.PREFERRED_SUBTITLES -> LanguageField(stringResource(R.string.settings_preferred_subtitles), player.preferredSubtitleLanguage) { v ->
                actions.updatePlayer { it.copy(preferredSubtitleLanguage = v) }
            }
            SettingKey.SUBTITLE_SIZE -> SliderSetting(
                stringResource(R.string.settings_subtitle_size), player.subtitleStyle.textSizeScale, 0.5f..2f,
                stringResource(R.string.settings_value_percent, (player.subtitleStyle.textSizeScale * 100).roundToInt()), steps = 14,
            ) { v -> actions.updatePlayer { it.copy(subtitleStyle = it.subtitleStyle.copy(textSizeScale = (v * 10).roundToInt() / 10f)) } }
            SettingKey.SUBTITLE_BACKGROUND -> Choice(
                title = stringResource(R.string.settings_subtitle_background),
                options = SubtitleBackground.entries.map { it to stringResource(it.labelRes) },
                selected = SubtitleBackground.of(player.subtitleStyle.backgroundColor),
                onSelect = { bg -> actions.updatePlayer { it.copy(subtitleStyle = it.subtitleStyle.copy(backgroundColor = bg.applyTo(it.subtitleStyle.backgroundColor))) } },
            )
            SettingKey.SUBTITLE_OUTLINE -> Toggle(stringResource(R.string.settings_subtitle_outline), stringResource(R.string.settings_subtitle_outline_summary), player.subtitleStyle.edgeOutline) { v ->
                actions.updatePlayer { it.copy(subtitleStyle = it.subtitleStyle.copy(edgeOutline = v)) }
            }
            SettingKey.ADD_SOURCE -> Clickable(stringResource(R.string.settings_add_source), stringResource(R.string.settings_add_source_types), Icons.Filled.Add, actions::addSource)
            SettingKey.SYNC_ALL -> Clickable(stringResource(R.string.settings_sync_all), null, Icons.Filled.Sync, actions::syncAll)
            SettingKey.MANAGE_CATEGORIES -> Clickable(stringResource(R.string.settings_manage_categories), stringResource(R.string.settings_manage_categories_summary), null, actions::openCategoryEditor)
            SettingKey.BACKGROUND_SYNC -> Choice(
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
            SettingKey.WIFI_ONLY -> Toggle(stringResource(R.string.settings_wifi_only), stringResource(R.string.settings_wifi_only_summary), prefs.syncWifiOnly) { v ->
                actions.setBackgroundSync(prefs.backgroundSync, v)
            }
            SettingKey.EPG_OFFSET -> SliderSetting(
                stringResource(R.string.settings_epg_offset), player.epgGlobalOffsetMinutes.toFloat(), -180f..180f,
                stringResource(R.string.settings_value_minutes, player.epgGlobalOffsetMinutes), steps = 23,
            ) { v -> actions.updatePlayer { it.copy(epgGlobalOffsetMinutes = (v / 15f).roundToInt() * 15) } }
            SettingKey.EPG_KEEP -> SliderSetting(
                stringResource(R.string.settings_epg_keep), prefs.epgDaysToKeep.toFloat(), 1f..14f,
                pluralStringResource(R.plurals.settings_value_days, prefs.epgDaysToKeep, prefs.epgDaysToKeep), steps = 12,
            ) { v -> actions.updatePreferences { it.copy(epgDaysToKeep = v.roundToInt()) } }
            SettingKey.REMINDERS -> Toggle(stringResource(R.string.settings_reminders), stringResource(R.string.settings_reminders_summary), prefs.remindersEnabled) { v ->
                actions.updatePreferences { it.copy(remindersEnabled = v) }
            }
            SettingKey.REMINDER_LEAD -> SliderSetting(
                stringResource(R.string.settings_reminder_lead), prefs.reminderLeadMinutes.toFloat(), 0f..30f,
                stringResource(R.string.settings_value_minutes, prefs.reminderLeadMinutes), steps = 5,
            ) { v -> actions.updatePreferences { it.copy(reminderLeadMinutes = (v / 5f).roundToInt() * 5) } }
            SettingKey.PARENTAL_PIN -> Clickable(
                stringResource(if (state.isPinSet) R.string.settings_pin_change_or_remove else R.string.settings_pin_set),
                stringResource(if (state.isPinSet) R.string.settings_pin_active else R.string.settings_pin_summary),
                null,
                actions::openPinDialog,
            )
            SettingKey.OPENSUBTITLES -> Clickable(
                stringResource(R.string.settings_opensubtitles),
                stringResource(if (state.openSubtitlesConfigured) R.string.settings_opensubtitles_configured else R.string.settings_opensubtitles_missing),
                null,
                actions::openOpenSubtitles,
            )
            SettingKey.TRAKT -> Clickable(
                stringResource(R.string.settings_trakt),
                stringResource(
                    when {
                        state.traktConnected -> R.string.settings_trakt_connected
                        state.traktConfigured -> R.string.settings_trakt_configured
                        else -> R.string.settings_trakt_missing
                    },
                ),
                null,
                actions::openTrakt,
            )
            SettingKey.DOWNLOADS -> Clickable(stringResource(R.string.settings_offline_downloads), stringResource(R.string.settings_offline_downloads_summary), null, actions::openDownloads)
            SettingKey.CLEAR_IMAGE_CACHE -> Clickable(stringResource(R.string.settings_clear_image_cache), stringResource(R.string.settings_clear_image_cache_summary), null, actions::clearImageCache)
            SettingKey.CLEAR_EPG -> Clickable(stringResource(R.string.settings_clear_epg), stringResource(R.string.settings_clear_epg_summary), null, actions::clearEpg)
            SettingKey.EXPERT_MODE -> Column {
                Toggle(stringResource(R.string.settings_expert_mode), stringResource(R.string.settings_expert_mode_summary), prefs.expertMode) { v ->
                    actions.updatePreferences { it.copy(expertMode = v) }
                }
                if (!prefs.expertMode) InfoText(stringResource(R.string.settings_expert_hint))
            }
            SettingKey.DECODER -> Choice(
                title = stringResource(R.string.settings_decoder),
                options = listOf(
                    DecoderMode.HARDWARE_PREFERRED to stringResource(R.string.settings_decoder_hw_preferred),
                    DecoderMode.HARDWARE_ONLY to stringResource(R.string.settings_decoder_hw_only),
                    DecoderMode.SOFTWARE_PREFERRED to stringResource(R.string.settings_decoder_sw_preferred),
                ),
                selected = player.decoderMode,
                onSelect = { mode -> actions.updatePlayer { it.copy(decoderMode = mode) } },
            )
            SettingKey.BUFFER -> SliderSetting(
                stringResource(R.string.settings_buffer), player.minBufferMs / 1000f, 5f..60f,
                stringResource(R.string.settings_value_seconds, player.minBufferMs / 1000), steps = 10,
            ) { v -> actions.updatePlayer { it.copy(minBufferMs = v.roundToInt() * 1000, maxBufferMs = maxOf(it.maxBufferMs, v.roundToInt() * 1000 + 10_000)) } }
            SettingKey.TUNNELING -> Toggle(stringResource(R.string.settings_tunneling), stringResource(R.string.settings_tunneling_summary), player.tunneling) { v ->
                actions.updatePlayer { it.copy(tunneling = v) }
            }
            SettingKey.FRAME_RATE -> Choice(
                title = stringResource(R.string.settings_frame_rate),
                options = listOf(
                    FrameRateMode.OFF to stringResource(R.string.settings_frame_rate_off),
                    FrameRateMode.SEAMLESS to stringResource(R.string.settings_frame_rate_seamless),
                    FrameRateMode.ALWAYS to stringResource(R.string.settings_frame_rate_always),
                ),
                selected = player.frameRateMode,
                onSelect = { mode -> actions.updatePlayer { it.copy(frameRateMode = mode) } },
            )
            SettingKey.MAX_RECONNECTS -> SliderSetting(
                stringResource(R.string.settings_max_reconnects), player.maxReconnectAttempts.toFloat(), 1f..20f,
                "${player.maxReconnectAttempts}", steps = 18,
            ) { v -> actions.updatePlayer { it.copy(maxReconnectAttempts = v.roundToInt()) } }
            SettingKey.APP_INFO -> InfoRow(stringResource(R.string.settings_diag_app_version), diagnostics.appVersion.ifBlank { "–" })
            SettingKey.DEVICE_INFO -> Column {
                InfoRow(stringResource(R.string.settings_diag_android), stringResource(R.string.settings_diag_android_value, diagnostics.androidRelease, diagnostics.sdkInt))
                InfoRow(stringResource(R.string.settings_diag_device), diagnostics.device)
            }
            SettingKey.CRASH_REPORT -> CrashReportItem(crashReport, actions)
            SettingKey.ABOUT_TEXT -> InfoRow(stringResource(R.string.settings_about_version, diagnostics.appVersion), stringResource(R.string.settings_about_text))
            SettingKey.SOURCE_LIST, SettingKey.PROFILE_LIST -> Unit
            SettingKey.ADD_PROFILE -> Clickable(stringResource(R.string.settings_profile_add), stringResource(R.string.settings_profile_add_summary), Icons.Filled.Add, actions::addProfile)
            SettingKey.BACKUP_EXPORT -> Clickable(stringResource(R.string.settings_backup_export), stringResource(if (state.backupBusy) R.string.settings_backup_busy else R.string.settings_backup_export_summary), null, actions::exportBackup)
            SettingKey.BACKUP_IMPORT -> Clickable(stringResource(R.string.settings_backup_import), stringResource(if (state.backupBusy) R.string.settings_backup_busy else R.string.settings_backup_import_summary), null, actions::importBackup)
        }
    }
}

/** Untertitel-Hintergrund als drei verständliche Stufen statt freier Alpha-Werte (Farbe bleibt erhalten). */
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

@Composable
private fun CrashReportItem(report: String?, actions: SettingsActions) {
    Column(Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s)) {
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
                val buttonShape = MaterialTheme.shapes.extraLarge
                OutlinedButton(onClick = { actions.shareCrashReport(report) }, modifier = Modifier.c0reFocusIndication(shape = buttonShape)) {
                    Icon(Icons.Outlined.Share, contentDescription = null)
                    Text(stringResource(R.string.settings_crash_share), modifier = Modifier.padding(start = C0reTheme.spacing.s))
                }
                OutlinedButton(onClick = { actions.copyCrashReport(report) }, modifier = Modifier.c0reFocusIndication(shape = buttonShape)) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                    Text(stringResource(R.string.settings_crash_copy), modifier = Modifier.padding(start = C0reTheme.spacing.s))
                }
                OutlinedButton(onClick = actions::clearCrashReport, modifier = Modifier.c0reFocusIndication(shape = buttonShape)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                    Text(stringResource(R.string.settings_crash_delete), modifier = Modifier.padding(start = C0reTheme.spacing.s))
                }
            }
        }
        InfoText(stringResource(R.string.settings_crash_hint), Modifier.padding(top = C0reTheme.spacing.s))
    }
}

private const val CRASH_PREVIEW_LINES = 6

@Composable
private fun SourceRow(source: SourceConfig, status: SyncStatus, onEdit: () -> Unit, onSync: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit) {
    val running = status as? SyncStatus.Running
    val isRunning = running?.sourceId == source.id
    val locale = LocalConfiguration.current.locales[0]
    val syncedFormat = remember(locale) { LocalizedTimeFormat.dateTime(locale, FormatStyle.SHORT, FormatStyle.SHORT) }
    val numberFormat = remember(locale) { java.text.NumberFormat.getIntegerInstance(locale) }
    val lastSyncedAt = source.lastSyncedAt
    val subtitle = when {
        running != null && isRunning -> stringResource(phaseLabel(running.phase)) +
            if (running.processed > 0) " · ${numberFormat.format(running.processed)}" else ""
        status is SyncStatus.Failed && status.sourceId == source.id -> stringResource(R.string.settings_sync_error, status.message)
        status is SyncStatus.Finished && status.sourceId == source.id -> with(status.report) {
            listOfNotNull(
                channels.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_channels, it, it) },
                movies.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_movies, it, it) },
                series.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_series, it, it) },
                programs.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_programs, it, it) },
            ).joinToString(" · ").ifEmpty { stringResource(R.string.settings_sync_nothing_found) } +
                (if (skipped + failed + duplicates > 0) "\n" + stringResource(R.string.settings_import_report, channels + movies + series, skipped, failed, duplicates) else "") +
                warnings.firstOrNull()?.let { "\n$it" }.orEmpty()
        }
        lastSyncedAt != null -> stringResource(R.string.settings_last_synced, LocalizedTimeFormat.format(syncedFormat, lastSyncedAt))
        else -> stringResource(R.string.settings_never_synced)
    }
    val shape = MaterialTheme.shapes.large
    val iconShape = MaterialTheme.shapes.extraLarge
    Column {
        ListItem(
            headlineContent = { Text(source.name) },
            overlineContent = { Text(source.type.label()) },
            supportingContent = { Text(subtitle) },
            trailingContent = {
                Row {
                    IconButton(onClick = onSync, enabled = !isRunning, modifier = Modifier.c0reFocusIndication(shape = iconShape)) {
                        Icon(Icons.Filled.Sync, contentDescription = stringResource(R.string.settings_sync))
                    }
                    IconButton(onClick = onShare, modifier = Modifier.c0reFocusIndication(shape = iconShape)) {
                        Icon(Icons.Filled.QrCode2, contentDescription = stringResource(R.string.settings_qr_share))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.c0reFocusIndication(shape = iconShape)) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.settings_remove))
                    }
                }
            },
            modifier = Modifier
                .settingRow(shape)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.settings_source_edit_title), onClick = onEdit),
        )
        if (isRunning) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l))
    }
}

@StringRes
private fun phaseLabel(phase: SyncPhase): Int = when (phase) {
    SyncPhase.CONNECTING -> R.string.settings_phase_connecting
    SyncPhase.CHANNELS -> R.string.settings_phase_channels
    SyncPhase.MOVIES -> R.string.settings_phase_movies
    SyncPhase.SERIES -> R.string.settings_phase_series
    SyncPhase.EPG -> R.string.settings_phase_epg
    SyncPhase.CLEANUP -> R.string.settings_phase_cleanup
}

/** Gemeinsame Zeilen-Optik: Innenabstand, sichtbarer D-Pad-Fokus (ohne Skalierung in Listen), Clip für Ripple. */
internal fun Modifier.settingRow(shape: Shape): Modifier = this
    .padding(horizontal = 8.dp, vertical = 2.dp)
    .c0reFocusIndication(shape = shape, focusedScale = 1f)
    .clip(shape)

@Composable
private fun Clickable(title: String, subtitle: String?, icon: ImageVector?, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = if (subtitle != null) {
            { Text(subtitle) }
        } else {
            null
        },
        leadingContent = if (icon != null) {
            { Icon(icon, contentDescription = null) }
        } else {
            null
        },
        modifier = Modifier.settingRow(MaterialTheme.shapes.large).clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    // Eine einzige Fokus-/Klickfläche für die ganze Zeile; der Switch selbst ist nur Anzeige (Rolle „Switch“).
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        modifier = Modifier.settingRow(MaterialTheme.shapes.large).toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    )
}

@Composable
private fun InfoRow(title: String, value: String) {
    // Fokussierbar, damit D-Pad-Nutzer (TV) auch reine Infozeilen erreichen und die Liste mitscrollt.
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(value) },
        modifier = Modifier.settingRow(MaterialTheme.shapes.large).semantics(mergeDescendants = true) {}.focusable(),
    )
}

@Composable
private fun InfoText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.xs),
    )
}

@Composable
private fun SliderSetting(title: String, value: Float, range: ClosedFloatingPointRange<Float>, label: String, steps: Int = 0, onChange: (Float) -> Unit) {
    var local by remember(value) { mutableStateOf(value) }
    Column(Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onChange(local) },
            valueRange = range,
            steps = steps,
            modifier = Modifier.c0reFocusIndication(shape = MaterialTheme.shapes.small, focusedScale = 1f),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val chipShape = MaterialTheme.shapes.small
    Column(Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            options.forEach { (value, label) ->
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    label = { Text(label) },
                    modifier = Modifier.c0reFocusIndication(shape = chipShape),
                )
            }
        }
    }
}

@Composable
private fun LanguageField(label: String, value: String?, onChange: (String?) -> Unit) {
    var text by remember(value) { mutableStateOf(value.orEmpty()) }
    OutlinedTextField(
        value = text,
        onValueChange = { v ->
            text = v.filter(Char::isLetter).take(3).lowercase()
            onChange(text.ifEmpty { null })
        },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.xs),
    )
}

@Composable
private fun PinSettingsDialog(isPinSet: Boolean, onSave: (String, String?) -> Unit, onClear: (String) -> Unit, onDismiss: () -> Unit) {
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = newPin.length in 4..8 && newPin == confirm && (!isPinSet || current.length >= 4)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isPinSet) R.string.settings_pin_change else R.string.settings_pin_set)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                if (isPinSet) PinField(stringResource(R.string.settings_pin_current), current) { current = it }
                PinField(stringResource(R.string.settings_pin_new), newPin) { newPin = it }
                PinField(stringResource(R.string.settings_pin_repeat), confirm) { confirm = it }
                if (isPinSet) {
                    TextButton(onClick = { onClear(current) }, enabled = current.length >= 4) { Text(stringResource(R.string.settings_pin_disable)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(newPin, current.ifEmpty { null }) }, enabled = valid) { Text(stringResource(R.string.settings_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
    )
}

@Composable
private fun PinField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(8)) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    )
}

@Composable
private fun CredentialsDialog(title: String, hint: String, fields: List<Pair<String, Boolean>>, onSave: (List<String>) -> Unit, onDismiss: () -> Unit) {
    val values = remember { mutableStateOf(List(fields.size) { "" }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                Text(hint, style = MaterialTheme.typography.bodySmall)
                fields.forEachIndexed { index, (label, secret) ->
                    OutlinedTextField(
                        value = values.value[index],
                        onValueChange = { v -> values.value = values.value.toMutableList().also { it[index] = v } },
                        label = { Text(label) },
                        singleLine = true,
                        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                    )
                }
                Text(stringResource(R.string.settings_credentials_clear_hint), style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(values.value) }) { Text(stringResource(R.string.settings_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
    )
}

@Composable
private fun TraktDialog(
    connected: Boolean,
    configured: Boolean,
    login: TraktLoginState,
    onSaveClient: (String, String) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    var clientId by remember { mutableStateOf("") }
    var clientSecret by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_trakt)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                when {
                    login is TraktLoginState.AwaitingUser -> {
                        Text(stringResource(R.string.settings_trakt_open_url, login.verificationUrl))
                        Text(login.userCode, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    connected -> Text(stringResource(R.string.settings_trakt_connected_message))
                    else -> {
                        Text(stringResource(R.string.settings_trakt_setup_hint), style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(clientId, { clientId = it }, label = { Text(stringResource(R.string.settings_trakt_client_id)) }, singleLine = true)
                        OutlinedTextField(
                            clientSecret,
                            { clientSecret = it },
                            label = { Text(stringResource(R.string.settings_trakt_client_secret)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                        )
                        TextButton(onClick = { onSaveClient(clientId, clientSecret) }, enabled = clientId.isNotBlank()) { Text(stringResource(R.string.settings_trakt_save_client)) }
                    }
                }
                if (login is TraktLoginState.Failed) Text(login.message, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            when {
                connected -> TextButton(onClick = onDisconnect) { Text(stringResource(R.string.settings_trakt_disconnect)) }
                configured && login !is TraktLoginState.AwaitingUser -> TextButton(onClick = onConnect) { Text(stringResource(R.string.settings_trakt_connect)) }
                else -> Unit
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_close)) } },
    )
}
