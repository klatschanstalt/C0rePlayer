package com.c0replayer.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.crash.CrashReportStore
import com.c0replayer.core.common.text.UiText
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.data.profile.HiddenCategories
import com.c0replayer.core.datastore.ParentalControl
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.SyncInterval
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import android.net.Uri
import com.c0replayer.core.data.backup.BackupException
import com.c0replayer.core.data.backup.BackupManager
import com.c0replayer.core.data.backup.RestoreOutcome
import com.c0replayer.core.data.backup.BackupPayload
import com.c0replayer.core.data.backup.BackupSummary
import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.data.profile.ProfileResult
import com.c0replayer.core.model.Profile
import com.c0replayer.core.data.sync.ConnectionTestInfo
import com.c0replayer.core.data.sync.SourceConnectionTester
import com.c0replayer.core.data.sync.SyncFailureKind
import com.c0replayer.core.common.net.LocalNetworkAddress
import com.c0replayer.core.common.net.LocalNetworkPolicy
import com.c0replayer.core.common.AppError
import com.c0replayer.core.common.R as CommonR
import com.c0replayer.core.data.source.SourceSecrets
import com.c0replayer.core.data.transfer.SourceTransfer
import com.c0replayer.core.data.sync.SourceSessions
import com.c0replayer.core.data.sync.SyncScheduler
import com.c0replayer.core.data.trakt.TraktLoginState
import com.c0replayer.core.data.trakt.TraktRepository
import com.c0replayer.core.data.sync.SourceSyncRepository
import com.c0replayer.core.data.sync.SyncStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Eingaben des Quellen-Editors (Geheimnisse werden getrennt und verschlüsselt gespeichert). */
data class SourceDraft(
    val id: Long = 0,
    val type: SourceType = SourceType.M3U,
    val name: String = "",
    val url: String = "",
    val username: String = "",
    val secret: String = "",
    val epgUrl: String = "",
    val userAgent: String = "",
    val epgOffsetMinutes: Int = 0,
) {
    val requiresUsername: Boolean get() = type in setOf(SourceType.XTREAM, SourceType.JELLYFIN, SourceType.EMBY)
    val requiresSecret: Boolean get() = type in setOf(SourceType.XTREAM, SourceType.PLEX, SourceType.JELLYFIN, SourceType.EMBY)
    val isValid: Boolean
        get() = name.isNotBlank() && url.isNotBlank() && (!requiresUsername || username.isNotBlank()) && (!requiresSecret || secret.isNotBlank() || id != 0L)
}

data class SettingsUiState(
    val sources: List<SourceConfig> = emptyList(),
    val syncStatus: SyncStatus = SyncStatus.Idle,
    val preferences: UserPreferences = UserPreferences(),
    val isPinSet: Boolean = false,
    val openSubtitlesConfigured: Boolean = false,
    val traktConfigured: Boolean = false,
    val traktConnected: Boolean = false,
    val profiles: List<Profile> = emptyList(),
    val activeProfileId: Long = Profile.DEFAULT_ID,
    val backupBusy: Boolean = false,
    /** Android 17: `null` = nicht relevant (API < 37), sonst Status der Local-Network-Berechtigung. */
    val localNetworkGranted: Boolean? = null,
    /** Gesperrte Kategorien sind für diese Sitzung per PIN freigegeben. */
    val categoriesUnlocked: Boolean = false,
)

private data class BaseState(
    val sources: List<SourceConfig>,
    val status: SyncStatus,
    val preferences: UserPreferences,
    val profiles: List<Profile>,
)

/** Profil-Aktionen, die beim Verlassen eines Kinderprofils die PIN brauchen können. */
sealed interface ProfileAction {
    data class Select(val id: Long) : ProfileAction
    data class Delete(val id: Long) : ProfileAction
    data class Save(val id: Long?, val name: String, val isKids: Boolean) : ProfileAction
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sources: SourceRepository,
    private val syncRepository: SourceSyncRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val secureStorage: SecureStorage,
    private val sourceSecrets: SourceSecrets,
    private val parentalControl: ParentalControl,
    private val hiddenCategories: HiddenCategories,
    private val database: C0reDatabase,
    private val connectionTester: SourceConnectionTester,
    private val traktRepository: TraktRepository,
    private val syncScheduler: SyncScheduler,
    private val clock: Clock,
    private val crashReports: CrashReportStore,
    private val profileRepository: ProfileRepository,
    private val backupManager: BackupManager,
    private val localNetwork: com.c0replayer.core.common.net.LocalNetworkGate,
) : ViewModel() {

    /** Letzter lokal gespeicherter Absturz-/Fehlerbericht (nur Anzeige/Teilen, kein Upload). */
    private val _crashReport = MutableStateFlow<String?>(null)
    val crashReport: StateFlow<String?> = _crashReport.asStateFlow()

    init {
        viewModelScope.launch { _crashReport.value = withContext(Dispatchers.IO) { crashReports.read() } }
    }

    fun clearCrashReport() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { crashReports.clear() }
            _crashReport.value = null
            _message.value = UiText.of(R.string.settings_msg_crash_report_deleted)
        }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(sources.sources(), syncRepository.status, preferencesRepository.preferences, profileRepository.profiles) { s, st, p, pr ->
            BaseState(s, st, p, pr)
        },
        parentalControl.isPinSet,
        secureStorage.openSubtitlesApiKey,
        traktRepository.configured,
        traktRepository.connected,
    ) { base, pin, osKey, traktCfg, traktConn ->
        SettingsUiState(
            base.sources, base.status, base.preferences, pin, !osKey.isNullOrBlank(), traktCfg, traktConn,
            base.profiles, base.preferences.activeProfileId,
        )
    }.combine(localNetwork.status) { s, ln -> s.copy(localNetworkGranted = ln) }
        .combine(hiddenCategories.unlocked) { s, open -> s.copy(categoriesUnlocked = open) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    /** Einmalige Snackbar-Meldung als sprachneutraler [UiText] (Auflösung erst in der UI). */
    private val _message = MutableStateFlow<UiText?>(null)
    val message: StateFlow<UiText?> = _message.asStateFlow()

    private val _testing = MutableStateFlow(false)
    val testing: StateFlow<Boolean> = _testing.asStateFlow()

    private val _trakt = MutableStateFlow<TraktLoginState>(TraktLoginState.Idle)
    val traktLogin: StateFlow<TraktLoginState> = _trakt.asStateFlow()
    private var traktJob: Job? = null

    fun consumeMessage() {
        _message.value = null
    }

    // ------------------------------------------------------------ Quellen

    /** Laedt die Vorbelegung des Editors mit den echten (vollstaendigen) URLs aus dem SecureStorage. */
    fun loadDraft(source: SourceConfig, onReady: (SourceDraft) -> Unit) {
        viewModelScope.launch { onReady(draftFor(sourceSecrets.full(source))) }
    }

    fun draftFor(source: SourceConfig): SourceDraft = SourceDraft(
        id = source.id, type = source.type, name = source.name, url = source.url, username = source.username.orEmpty(),
        secret = "", epgUrl = source.epgUrl.orEmpty(), userAgent = source.userAgent.orEmpty(), epgOffsetMinutes = source.epgOffsetMinutes,
    )

    /** Prüft die Verbindung, ohne zu speichern. */
    fun testConnection(draft: SourceDraft) {
        viewModelScope.launch {
            _testing.value = true
            localNetwork.ensureFor(draft.url.trim())
            val secret = draft.secret.ifBlank { if (draft.id != 0L) storedSecret(draft) else "" }
            val result = connectionTester.test(draft.type, draft.url.trim(), draft.username.trim(), secret)
            _message.value = when (result) {
                is AppResult.Success -> when (val info = result.data) {
                    ConnectionTestInfo.AddressAccepted -> UiText.of(R.string.settings_msg_test_m3u)
                    is ConnectionTestInfo.XtreamConnected ->
                        if (info.status.isNullOrBlank()) UiText.of(R.string.settings_msg_test_connected)
                        else UiText.of(R.string.settings_msg_test_connected_status, info.status!!)
                    is ConnectionTestInfo.PlexLibraries -> UiText.Plural(R.plurals.settings_msg_test_plex, info.count)
                    ConnectionTestInfo.LoginSucceeded -> UiText.of(R.string.settings_msg_test_login)
                    is ConnectionTestInfo.StremioAddon ->
                        if (info.name.isNullOrBlank()) UiText.Plural(R.plurals.settings_msg_test_stremio_unnamed, info.catalogs)
                        else UiText.Plural(R.plurals.settings_msg_test_stremio, info.catalogs, listOf(info.name!!, info.catalogs))
                }
                is AppResult.Error ->
                    if (result.message == LocalNetworkPolicy.DENIED_MESSAGE || deniedLocalFailure(draft.url.trim(), result.error)) {
                        UiText.of(CommonR.string.local_network_error)
                    } else {
                        val (kind, detail) = SyncFailureKind.of(result.error)
                        val text = if (kind.usesDetail) UiText.of(kind.messageRes(), detail.orEmpty()) else UiText.of(kind.messageRes())
                        UiText.of(R.string.settings_msg_connection_failed, text)
                    }
            }
            _testing.value = false
        }
    }

    /** Timeout/Netzwerkfehler bei lokalem Ziel ohne Berechtigung (Android 17) ist kein Serverfehler. */
    private fun deniedLocalFailure(url: String, error: AppError): Boolean =
        localNetwork.status.value == false && LocalNetworkAddress.isLocalUrl(url) &&
            (error is AppError.Timeout || error is AppError.Network)

    private suspend fun storedSecret(draft: SourceDraft): String {
        val creds = secureStorage.credentials(draft.id) ?: return ""
        return if (draft.type == SourceType.PLEX) creds.accessToken.orEmpty() else creds.password.orEmpty()
    }

    fun saveSource(draft: SourceDraft) {
        viewModelScope.launch {
            localNetwork.ensureFor(draft.url.trim())
            val existing = if (draft.id != 0L) sources.get(draft.id) else null
            val config = SourceConfig(
                id = draft.id,
                name = draft.name.trim(),
                type = draft.type,
                url = draft.url.trim(),
                username = draft.username.trim().ifEmpty { null },
                epgUrl = draft.epgUrl.trim().ifEmpty { null },
                userAgent = com.c0replayer.core.model.UserAgents.format(com.c0replayer.core.model.UserAgents.parse(draft.userAgent)),
                epgOffsetMinutes = draft.epgOffsetMinutes,
                sortOrder = existing?.sortOrder ?: uiState.value.sources.size,
                lastSyncedAt = existing?.lastSyncedAt,
                createdAt = existing?.createdAt ?: clock.nowMs(),
            )
            val id = if (existing != null) {
                sourceSecrets.update(config)
                existing.id
            } else {
                sourceSecrets.add(config)
            }
            if (draft.secret.isNotBlank()) {
                val creds = when (draft.type) {
                    SourceType.PLEX -> SourceCredentials(accessToken = draft.secret.trim(), userId = SourceSessions.deviceId(config.copy(id = id)))
                    else -> SourceCredentials(password = draft.secret)
                }
                secureStorage.setCredentials(id, creds)
            }
            sync(id)
        }
    }

    /** QR-Inhalt einer Quelle; [code] ist nur bei eingeschlossenen Zugangsdaten gesetzt (Einmal-Code zur Anzeige). */
    data class QrShare(val payload: String, val code: String?)

    suspend fun createQrShare(source: SourceConfig, includeCredentials: Boolean): QrShare? = try {
        val creds = if (includeCredentials) secureStorage.credentials(source.id) else null
        val fullSource = sourceSecrets.full(source)
        val code = if (includeCredentials) SourceTransfer.newCode() else null
        val payload = withContext(Dispatchers.Default) {
            SourceTransfer.encode(fullSource, creds, includeCredentials, code?.toCharArray())
        }
        QrShare(payload, code)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        _message.value = UiText.of(R.string.settings_qr_error)
        null
    }

    fun qrKind(text: String): SourceTransfer.Kind = SourceTransfer.kindOf(text)

    fun reportQrMessage(resId: Int) {
        _message.value = UiText.of(resId)
    }

    /** Legt die gescannte Quelle an. Liefert das Ergebnis, damit die UI bei falschem Code erneut fragen kann. */
    suspend fun importQr(text: String, code: String?): SourceTransfer.DecodeResult {
        val result = withContext(Dispatchers.Default) {
            SourceTransfer.decode(text, code?.let { SourceTransfer.normalizeCode(it).toCharArray() })
        }
        when (result) {
            is SourceTransfer.DecodeResult.Success -> {
                val t = result.transferred
                val config = t.source.copy(sortOrder = uiState.value.sources.size, createdAt = clock.nowMs())
                val id = sourceSecrets.add(config)
                t.credentials?.let { creds ->
                    val fixed = if (config.type == SourceType.PLEX) {
                        creds.copy(userId = SourceSessions.deviceId(config.copy(id = id)))
                    } else {
                        creds
                    }
                    secureStorage.setCredentials(id, fixed)
                }
                _message.value = UiText.of(R.string.settings_qr_imported, config.name)
                sync(id)
            }
            SourceTransfer.DecodeResult.WrongCode -> _message.value = UiText.of(R.string.settings_qr_wrong_code)
            SourceTransfer.DecodeResult.Invalid -> _message.value = UiText.of(R.string.settings_qr_invalid)
        }
        return result
    }

    fun deleteSource(source: SourceConfig) {
        viewModelScope.launch {
            sources.delete(source.id) // Kaskade entfernt Kategorien, Sender, VOD, Episoden
            withContext(Dispatchers.IO) {
                database.epgDao().deleteStale(source.id, syncToken = Long.MIN_VALUE)
            }
            secureStorage.setCredentials(source.id, null)
            _message.value = UiText.of(R.string.settings_msg_source_removed, source.name)
        }
    }

    fun sync(sourceId: Long) {
        viewModelScope.launch {
            sources.get(sourceId)?.let { localNetwork.ensureFor(it.url) }
            syncRepository.sync(sourceId)
        }
    }

    fun requestLocalNetwork() {
        viewModelScope.launch { localNetwork.ensureGranted() }
    }

    fun openAppSettings() = localNetwork.openAppSettings()

    fun syncAll() {
        viewModelScope.launch {
            if (uiState.value.sources.any { LocalNetworkAddress.isLocalUrl(it.url) }) localNetwork.ensureGranted()
            syncRepository.syncAll()
        }
    }

    // ------------------------------------------------------------ Präferenzen

    fun updatePlayer(transform: (PlayerSettings) -> PlayerSettings) {
        viewModelScope.launch { preferencesRepository.updatePlayer(transform) }
    }

    fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch { preferencesRepository.update(transform) }
    }

    /** Automatischer Hintergrund-Abgleich: speichern und WorkManager sofort neu planen bzw. stornieren. */
    fun setBackgroundSync(interval: SyncInterval, wifiOnly: Boolean) {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(backgroundSync = interval, syncWifiOnly = wifiOnly) }
            syncScheduler.apply(interval, wifiOnly)
        }
    }

    // ------------------------------------------------------------ Kindersicherung

    fun setPin(newPin: String, currentPin: String?) {
        viewModelScope.launch {
            _message.value = when (val result = runCatching { parentalControl.setPin(newPin, currentPin) }.getOrElse { null }) {
                PinCheck.Success -> UiText.of(R.string.settings_msg_pin_saved)
                is PinCheck.Wrong -> UiText.Plural(R.plurals.settings_msg_pin_current_wrong, result.remainingAttempts)
                is PinCheck.LockedOut -> UiText.of(R.string.settings_msg_pin_locked_out)
                else -> UiText.of(R.string.settings_msg_pin_invalid)
            }
        }
    }

    /** Gesperrte Kategorien für diese Sitzung einblenden (PIN-geprüft); Fehlversuche zählen wie überall. */
    fun unlockCategories(pin: String) {
        viewModelScope.launch {
            when (val result = runCatching { hiddenCategories.unlock(pin) }.getOrElse { null }) {
                PinCheck.Success, PinCheck.NoPinSet -> Unit
                is PinCheck.Wrong -> _message.value = UiText.Plural(R.plurals.settings_msg_pin_current_wrong, result.remainingAttempts)
                is PinCheck.LockedOut -> _message.value = UiText.of(R.string.settings_msg_pin_locked_out)
                null -> _message.value = UiText.of(R.string.settings_msg_pin_wrong)
            }
        }
    }

    fun relockCategories() = hiddenCategories.lock()

    fun clearPin(currentPin: String) {
        viewModelScope.launch {
            _message.value = when (parentalControl.clearPin(currentPin)) {
                PinCheck.Success -> UiText.of(R.string.settings_msg_parental_disabled)
                is PinCheck.LockedOut -> UiText.of(R.string.settings_msg_pin_locked_out)
                else -> UiText.of(R.string.settings_msg_pin_wrong)
            }
        }
    }

    // ------------------------------------------------------------ Profile

    private val _profilePin = MutableStateFlow<ProfileAction?>(null)

    /** Gesetzt, solange eine Profil-Aktion auf die Eltern-PIN wartet. */
    val profilePinRequest: StateFlow<ProfileAction?> = _profilePin.asStateFlow()

    fun cancelProfilePin() {
        _profilePin.value = null
    }

    fun runProfileAction(action: ProfileAction, pin: String? = null) {
        viewModelScope.launch {
            val result = when (action) {
                is ProfileAction.Select -> profileRepository.switchTo(action.id, pin)
                is ProfileAction.Delete -> profileRepository.delete(action.id, pin)
                is ProfileAction.Save ->
                    if (action.id == null) profileRepository.create(action.name, action.isKids)
                    else profileRepository.update(action.id, action.name, action.isKids, pin)
            }
            when (result) {
                ProfileResult.Done -> {
                    _profilePin.value = null
                    if (action is ProfileAction.Select) _message.value = UiText.of(R.string.settings_msg_profile_switched)
                }
                ProfileResult.PinRequired -> _profilePin.value = action
                is ProfileResult.WrongPin -> {
                    _profilePin.value = action
                    _message.value = UiText.Plural(R.plurals.settings_msg_pin_current_wrong, result.remainingAttempts)
                }
                is ProfileResult.LockedOut -> {
                    _profilePin.value = null
                    _message.value = UiText.of(R.string.settings_msg_pin_locked_out)
                }
                ProfileResult.InvalidName -> _message.value = UiText.of(R.string.settings_msg_profile_name_invalid)
                ProfileResult.DuplicateName -> _message.value = UiText.of(R.string.settings_msg_profile_name_duplicate)
                ProfileResult.NotFound -> {
                    _profilePin.value = null
                    _message.value = UiText.of(R.string.settings_msg_profile_not_found)
                }
                ProfileResult.CannotDeleteDefault -> _message.value = UiText.of(R.string.settings_msg_profile_default_protected)
            }
        }
    }

    // ------------------------------------------------------------ Backup

    private val _backupBusy = MutableStateFlow(false)
    val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()

    private var pendingRestore: BackupPayload? = null
    private val _restorePreview = MutableStateFlow<BackupSummary?>(null)

    /** Inhalt eines erfolgreich entschlüsselten Backups; wartet auf die Bestätigung zum Ersetzen. */
    val restorePreview: StateFlow<BackupSummary?> = _restorePreview.asStateFlow()

    fun exportBackup(target: Uri, password: CharArray) {
        viewModelScope.launch {
            _backupBusy.value = true
            val ok = runCatching {
                val bytes = backupManager.export(password)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(target, "wt")?.use { it.write(bytes) } ?: error("no stream")
                }
            }.isSuccess
            password.fill('\u0000')
            _message.value = UiText.of(if (ok) R.string.settings_msg_backup_exported else R.string.settings_msg_backup_export_failed)
            _backupBusy.value = false
        }
    }

    /** Liest und entschlüsselt die Datei (ändert nichts) und zeigt danach die Bestätigung. */
    fun prepareRestore(source: Uri, password: CharArray) {
        viewModelScope.launch {
            _backupBusy.value = true
            try {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(source)?.use { readLimited(it, MAX_BACKUP_BYTES) }
                }
                if (bytes == null) {
                    _message.value = UiText.of(R.string.settings_msg_backup_read_failed)
                } else {
                    val payload = backupManager.decode(bytes, password)
                    pendingRestore = payload
                    _restorePreview.value = backupManager.summarize(payload)
                }
            } catch (e: BackupException) {
                _message.value = UiText.of(
                    when (e) {
                        is BackupException.WrongPasswordOrCorrupt -> R.string.settings_msg_backup_wrong_password
                        is BackupException.UnsupportedVersion -> R.string.settings_msg_backup_unsupported
                        is BackupException.InvalidFormat -> R.string.settings_msg_backup_invalid
                    },
                )
            } catch (e: java.io.IOException) {
                _message.value = UiText.of(R.string.settings_msg_backup_read_failed)
            } catch (e: SecurityException) {
                _message.value = UiText.of(R.string.settings_msg_backup_read_failed)
            } finally {
                password.fill('\u0000')
                _backupBusy.value = false
            }
        }
    }

    fun cancelRestore() {
        pendingRestore = null
        _restorePreview.value = null
    }

    /**
     * Ersetzt die Daten durch das Backup. Ist eine Kindersicherungs-PIN gesetzt, wird [pin] unmittelbar vorher
     * geprueft (Fehlversuchszaehler/Sperre inklusive); ohne korrekte PIN bleibt alles unveraendert.
     */
    fun confirmRestore(pin: String = "") {
        val payload = pendingRestore ?: return
        viewModelScope.launch {
            _backupBusy.value = true
            val check = runCatching { parentalControl.verify(pin) }.getOrElse { PinCheck.Wrong(0) }
            when (check) {
                PinCheck.Success, PinCheck.NoPinSet -> Unit
                is PinCheck.Wrong -> {
                    _message.value = UiText.Plural(R.plurals.settings_msg_pin_current_wrong, check.remainingAttempts)
                    _backupBusy.value = false
                    return@launch
                }
                is PinCheck.LockedOut -> {
                    _message.value = UiText.of(R.string.settings_msg_pin_locked_out)
                    cancelRestore()
                    _backupBusy.value = false
                    return@launch
                }
            }
            cancelRestore()
            _message.value = try {
                when (val outcome = backupManager.restoreCatching(payload)) {
                    is RestoreOutcome.Failed ->
                        UiText.of(if (outcome.rolledBack) R.string.settings_msg_backup_restore_rolled_back else R.string.settings_msg_backup_restore_failed)
                    is RestoreOutcome.Success -> {
                        val summary = outcome.summary
                        if (summary.failedSyncs > 0) UiText.Plural(R.plurals.settings_msg_backup_restored_partial, summary.failedSyncs)
                        else UiText.Plural(R.plurals.settings_msg_backup_restored, summary.sources)
                    }
                }
            } finally {
                _backupBusy.value = false
            }
        }
    }

    private fun readLimited(input: java.io.InputStream, max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            if (out.size() + n > max) throw java.io.IOException("backup too large")
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    // ------------------------------------------------------------ Dienste

    fun saveOpenSubtitles(apiKey: String, username: String, password: String) {
        viewModelScope.launch {
            secureStorage.setOpenSubtitles(apiKey, username, password)
            _message.value = UiText.of(
                if (apiKey.isBlank()) R.string.settings_msg_opensubtitles_removed else R.string.settings_msg_opensubtitles_saved,
            )
        }
    }

    fun saveTraktClient(clientId: String, clientSecret: String) {
        viewModelScope.launch {
            traktRepository.saveClient(clientId, clientSecret)
            _message.value = UiText.of(R.string.settings_msg_trakt_client_saved)
        }
    }

    /** Trakt-Device-Flow über [TraktRepository]; bei Erfolg kurze Meldung und Dialog zurücksetzen. */
    fun startTraktLogin() {
        traktJob?.cancel()
        traktJob = viewModelScope.launch {
            traktRepository.login().collect { state ->
                if (state == TraktLoginState.Connected) {
                    _trakt.value = TraktLoginState.Idle
                    _message.value = UiText.of(R.string.settings_msg_trakt_connected)
                } else {
                    _trakt.value = state
                }
            }
        }
    }

    fun cancelTraktLogin() {
        traktJob?.cancel()
        _trakt.value = TraktLoginState.Idle
    }

    fun disconnectTrakt() {
        viewModelScope.launch { traktRepository.disconnect() }
    }

    // ------------------------------------------------------------ Speicher

    fun clearImageCache() {
        val loader = SingletonImageLoader.get(context)
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
        _message.value = UiText.of(R.string.settings_msg_image_cache_cleared)
    }

    fun clearEpg() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { database.epgDao().deleteEndedBefore(Long.MAX_VALUE) }
            _message.value = UiText.of(R.string.settings_msg_epg_cleared)
        }
    }
}

private const val MAX_BACKUP_BYTES = 32 * 1024 * 1024
