package com.c0replayer.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.datastore.ParentalControl
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.TraktTokens
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.network.mediabrowser.MediaBrowserClient
import com.c0replayer.core.network.mediabrowser.MediaBrowserFlavor
import com.c0replayer.core.network.plex.PlexClient
import com.c0replayer.core.network.plex.PlexServer
import com.c0replayer.core.network.stremio.StremioClient
import com.c0replayer.core.network.trakt.TraktClient
import com.c0replayer.core.network.trakt.TraktDevicePollResult
import com.c0replayer.core.network.xtream.XtreamClient
import com.c0replayer.feature.settings.sync.SourceSessions
import com.c0replayer.feature.settings.sync.SourceSyncManager
import com.c0replayer.feature.settings.sync.SyncStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

sealed interface TraktLoginState {
    data object Idle : TraktLoginState
    data class AwaitingUser(val userCode: String, val verificationUrl: String) : TraktLoginState
    data class Failed(val message: String) : TraktLoginState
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
    private val syncManager: SourceSyncManager,
    private val preferencesRepository: UserPreferencesRepository,
    private val secureStorage: SecureStorage,
    private val parentalControl: ParentalControl,
    private val database: C0reDatabase,
    private val xtream: XtreamClient,
    private val plex: PlexClient,
    private val mediaBrowser: MediaBrowserClient,
    private val stremio: StremioClient,
    private val trakt: TraktClient,
    private val clock: Clock,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(sources.sources(), syncManager.status, preferencesRepository.preferences) { s, st, p -> Triple(s, st, p) },
        parentalControl.isPinSet,
        secureStorage.openSubtitlesApiKey,
        secureStorage.traktConfigured,
        secureStorage.traktConnected,
    ) { (s, st, p), pin, osKey, traktCfg, traktConn ->
        SettingsUiState(s, st, p, pin, !osKey.isNullOrBlank(), traktCfg, traktConn)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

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
            val result: AppResult<String> = when (draft.type) {
                SourceType.M3U -> AppResult.Success("Adresse übernommen – der Inhalt wird beim Synchronisieren geprüft.")
                SourceType.XTREAM -> xtream.authenticate(draft.url, draft.username, secret).let { r ->
                    if (r is AppResult.Success) {
                        val info = r.data.userInfo
                        AppResult.Success("Verbunden" + (info.status?.let { " · Status: $it" } ?: ""))
                    } else r as AppResult.Error
                }
                SourceType.PLEX -> plex.getLibrarySections(PlexServer(draft.url.trimEnd('/'), secret, "c0replayer-test"))
                    .let { r -> if (r is AppResult.Success) AppResult.Success("${r.data.size} Bibliotheken gefunden") else r as AppResult.Error }
                SourceType.JELLYFIN, SourceType.EMBY -> mediaBrowser.authenticateByName(
                    if (draft.type == SourceType.EMBY) MediaBrowserFlavor.EMBY else MediaBrowserFlavor.JELLYFIN,
                    draft.url, draft.username, secret, "c0replayer-test",
                ).let { r -> if (r is AppResult.Success) AppResult.Success("Anmeldung erfolgreich") else r as AppResult.Error }
                SourceType.STREMIO -> stremio.getManifest(draft.url)
                    .let { r -> if (r is AppResult.Success) AppResult.Success("Addon: ${r.data.name ?: "unbenannt"} (${r.data.catalogs.size} Kataloge)") else r as AppResult.Error }
            }
            _message.value = when (result) {
                is AppResult.Success -> result.data
                is AppResult.Error -> "Verbindung fehlgeschlagen: ${result.message}"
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
            _message.value = "„${source.name}“ wurde entfernt"
        }
    }

    fun sync(sourceId: Long) {
        viewModelScope.launch { syncManager.sync(sourceId) }
    }

    fun syncAll() {
        viewModelScope.launch { syncManager.syncAll() }
    }

    // ------------------------------------------------------------ Präferenzen

    fun updatePlayer(transform: (PlayerSettings) -> PlayerSettings) {
        viewModelScope.launch { preferencesRepository.updatePlayer(transform) }
    }

    fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch { preferencesRepository.update(transform) }
    }

    // ------------------------------------------------------------ Kindersicherung

    fun setPin(newPin: String, currentPin: String?) {
        viewModelScope.launch {
            _message.value = when (val result = runCatching { parentalControl.setPin(newPin, currentPin) }.getOrElse { null }) {
                PinCheck.Success -> "PIN gespeichert"
                is PinCheck.Wrong -> "Aktueller PIN ist falsch (noch ${result.remainingAttempts} Versuche)"
                is PinCheck.LockedOut -> "Zu viele Fehlversuche – bitte später erneut versuchen"
                else -> "Der PIN muss aus 4 bis 8 Ziffern bestehen"
            }
        }
    }

    fun clearPin(currentPin: String) {
        viewModelScope.launch {
            _message.value = when (parentalControl.clearPin(currentPin)) {
                PinCheck.Success -> "Kindersicherung deaktiviert"
                is PinCheck.LockedOut -> "Zu viele Fehlversuche – bitte später erneut versuchen"
                else -> "PIN ist falsch"
            }
        }
    }

    // ------------------------------------------------------------ Dienste

    fun saveOpenSubtitles(apiKey: String, username: String, password: String) {
        viewModelScope.launch {
            secureStorage.setOpenSubtitles(apiKey, username, password)
            _message.value = if (apiKey.isBlank()) "OpenSubtitles-Zugang entfernt" else "OpenSubtitles-Zugang gespeichert"
        }
    }

    fun saveTraktClient(clientId: String, clientSecret: String) {
        viewModelScope.launch {
            secureStorage.setTraktClient(clientId, clientSecret)
            _message.value = "Trakt-App-Daten gespeichert"
        }
    }

    /** Trakt-Device-Flow: Code anzeigen, Benutzer bestätigt auf trakt.tv/activate, App fragt periodisch nach. */
    fun startTraktLogin() {
        traktJob?.cancel()
        traktJob = viewModelScope.launch {
            val (clientId, secret) = secureStorage.traktClient() ?: run {
                _trakt.value = TraktLoginState.Failed("Bitte zuerst Client-ID und Client-Secret eintragen")
                return@launch
            }
            val code = when (val r = trakt.requestDeviceCode(clientId)) {
                is AppResult.Success -> r.data
                is AppResult.Error -> {
                    _trakt.value = TraktLoginState.Failed(r.message)
                    return@launch
                }
            }
            _trakt.value = TraktLoginState.AwaitingUser(code.userCode, code.verificationUrl)
            var interval = code.intervalSec.coerceAtLeast(1) * 1000
            val deadline = clock.nowMs() + code.expiresInSec * 1000
            while (clock.nowMs() < deadline) {
                delay(interval)
                when (val poll = trakt.pollDeviceToken(clientId, secret, code.deviceCode)) {
                    is AppResult.Error -> Unit
                    is AppResult.Success -> when (val result = poll.data) {
                        is TraktDevicePollResult.Authorized -> {
                            secureStorage.setTraktTokens(TraktTokens(result.token.accessToken, result.token.refreshToken, result.token.expiresAtMs))
                            _trakt.value = TraktLoginState.Idle
                            _message.value = "Mit Trakt verbunden"
                            return@launch
                        }
                        TraktDevicePollResult.Pending -> Unit
                        TraktDevicePollResult.SlowDown -> interval += 1000
                        TraktDevicePollResult.Denied -> {
                            _trakt.value = TraktLoginState.Failed("Anmeldung wurde abgelehnt")
                            return@launch
                        }
                        else -> {
                            _trakt.value = TraktLoginState.Failed("Code abgelaufen oder ungültig – bitte erneut versuchen")
                            return@launch
                        }
                    }
                }
            }
            _trakt.value = TraktLoginState.Failed("Code abgelaufen – bitte erneut versuchen")
        }
    }

    fun cancelTraktLogin() {
        traktJob?.cancel()
        _trakt.value = TraktLoginState.Idle
    }

    fun disconnectTrakt() {
        viewModelScope.launch { secureStorage.setTraktTokens(null) }
    }

    // ------------------------------------------------------------ Speicher

    fun clearImageCache() {
        val loader = SingletonImageLoader.get(context)
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
        _message.value = "Bild-Cache geleert"
    }

    fun clearEpg() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { database.epgDao().deleteEndedBefore(Long.MAX_VALUE) }
            _message.value = "EPG-Daten gelöscht – sie werden bei der nächsten Synchronisierung neu geladen"
        }
    }
}
