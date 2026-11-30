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
import com.c0replayer.core.data.sync.SourceConnectionTester
import com.c0replayer.core.data.sync.SourceSessions
import com.c0replayer.core.data.sync.SyncScheduler
import com.c0replayer.core.data.trakt.TraktLoginState
import com.c0replayer.core.data.trakt.TraktRepository
import com.c0replayer.core.data.sync.SourceSyncRepository
import com.c0replayer.core.data.sync.SyncStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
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
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sources: SourceRepository,
    private val syncRepository: SourceSyncRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val secureStorage: SecureStorage,
    private val parentalControl: ParentalControl,
    private val database: C0reDatabase,
    private val connectionTester: SourceConnectionTester,
    private val traktRepository: TraktRepository,
    private val syncScheduler: SyncScheduler,
    private val clock: Clock,
    private val crashReports: CrashReportStore,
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
        combine(sources.sources(), syncRepository.status, preferencesRepository.preferences) { s, st, p -> Triple(s, st, p) },
        parentalControl.isPinSet,
        secureStorage.openSubtitlesApiKey,
        traktRepository.configured,
        traktRepository.connected,
    ) { (s, st, p), pin, osKey, traktCfg, traktConn ->
        SettingsUiState(s, st, p, pin, !osKey.isNullOrBlank(), traktCfg, traktConn)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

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

    fun draftFor(source: SourceConfig): SourceDraft = SourceDraft(
        id = source.id, type = source.type, name = source.name, url = source.url, username = source.username.orEmpty(),
        secret = "", epgUrl = source.epgUrl.orEmpty(), userAgent = source.userAgent.orEmpty(), epgOffsetMinutes = source.epgOffsetMinutes,
    )

    /** Prüft die Verbindung, ohne zu speichern. */
    fun testConnection(draft: SourceDraft) {
        viewModelScope.launch {
            _testing.value = true
            val secret = draft.secret.ifBlank { if (draft.id != 0L) storedSecret(draft) else "" }
            val result = connectionTester.test(draft.type, draft.url.trim(), draft.username.trim(), secret)
            _message.value = when (result) {
                is AppResult.Success -> UiText.Raw(result.data)
                is AppResult.Error -> UiText.of(R.string.settings_msg_connection_failed, result.message)
            }
            _testing.value = false
        }
    }

    private suspend fun storedSecret(draft: SourceDraft): String {
        val creds = secureStorage.credentials(draft.id) ?: return ""
        return if (draft.type == SourceType.PLEX) creds.accessToken.orEmpty() else creds.password.orEmpty()
    }

    fun saveSource(draft: SourceDraft) {
        viewModelScope.launch {
            val existing = if (draft.id != 0L) sources.get(draft.id) else null
            val config = SourceConfig(
                id = draft.id,
                name = draft.name.trim(),
                type = draft.type,
                url = draft.url.trim(),
                username = draft.username.trim().ifEmpty { null },
                epgUrl = draft.epgUrl.trim().ifEmpty { null },
                userAgent = draft.userAgent.trim().ifEmpty { null },
                epgOffsetMinutes = draft.epgOffsetMinutes,
                sortOrder = existing?.sortOrder ?: uiState.value.sources.size,
                lastSyncedAt = existing?.lastSyncedAt,
                createdAt = existing?.createdAt ?: clock.nowMs(),
            )
            val id = if (existing != null) {
                sources.update(config)
                existing.id
            } else {
                sources.add(config)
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
        viewModelScope.launch { syncRepository.sync(sourceId) }
    }

    fun syncAll() {
        viewModelScope.launch { syncRepository.syncAll() }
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

    fun clearPin(currentPin: String) {
        viewModelScope.launch {
            _message.value = when (parentalControl.clearPin(currentPin)) {
                PinCheck.Success -> UiText.of(R.string.settings_msg_parental_disabled)
                is PinCheck.LockedOut -> UiText.of(R.string.settings_msg_pin_locked_out)
                else -> UiText.of(R.string.settings_msg_pin_wrong)
            }
        }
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
