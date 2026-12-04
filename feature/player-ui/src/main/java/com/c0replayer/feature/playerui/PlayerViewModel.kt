package com.c0replayer.feature.playerui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.data.profile.HiddenCategories
import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.database.dao.WatchProgressDao
import com.c0replayer.feature.playerui.gesture.KidsChannelGuard
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.database.repository.VodRepository
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ContentResolver
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.SubtitleStyle
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.core.network.opensubtitles.OpenSubtitlesClient
import com.c0replayer.core.network.opensubtitles.SubtitleResult
import com.c0replayer.core.parsers.catchup.CatchupUrlBuilder
import com.c0replayer.core.player.cast.CastError
import com.c0replayer.core.player.cast.CastController
import com.c0replayer.core.player.engine.C0rePlayerManager
import com.c0replayer.core.player.engine.ExternalSubtitle
import com.c0replayer.core.player.engine.PlaybackRequest
import com.c0replayer.core.player.engine.PlayerUiState
import com.c0replayer.core.player.engine.StreamAlternative
import com.c0replayer.core.player.recording.Recording
import com.c0replayer.core.player.recording.RecordingController
import com.c0replayer.core.player.recording.RecordingRequest
import com.c0replayer.core.player.recording.RecordingStore
import com.c0replayer.core.player.engine.TrackOption
import com.c0replayer.core.player.pip.MiniPlayerState
import com.c0replayer.core.player.pip.PictureInPictureState
import com.c0replayer.core.player.pip.PipLogic
import com.c0replayer.core.player.pip.PlaybackTarget
import com.c0replayer.core.datastore.ParentalSession
import com.c0replayer.feature.playerui.gesture.ChannelZap
import com.c0replayer.feature.playerui.gesture.ZapHistory
import com.c0replayer.core.player.engine.VideoQualityOption
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.c0replayer.core.player.stats.PlaybackStats
import com.c0replayer.core.common.crash.CrashReportStore
import android.content.Context
import com.c0replayer.core.common.crash.SensitiveDataRedactor
import com.c0replayer.core.common.text.UiText
import com.c0replayer.core.common.time.LocalizedTimeFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Navigationsargumente des Players; genau eine Quelle (Sender, Film, Episode oder Fortschritts-Schlüssel) ist gesetzt. */
data class PlayerArgs(
    val channelId: Long = 0,
    val vodId: Long = 0,
    val episodeId: Long = 0,
    val programId: Long = 0,
    val progressKey: String? = null,
)

internal fun PlayerArgs.toTarget() = PlaybackTarget(channelId, vodId, episodeId, programId, progressKey)

/** Zustand außerhalb der Engine: Auflösung der Argumente und EPG-Infos für Live-Sender. */
data class PlayerScreenState(
    val isResolving: Boolean = false,
    val resolveError: UiText? = null,
    val channel: Channel? = null,
    val nowProgram: EpgProgram? = null,
    val nextProgram: EpgProgram? = null,
    /** Zuvor gespielter Live-Sender (für „Letzter Sender“); `null` ohne Vorgänger. */
    val previousChannelId: Long? = null,
)

/** Zustand der OpenSubtitles-Suche im Tonspur-/Untertitel-Menü. */
data class SubtitleSearchState(
    val isSearching: Boolean = false,
    val results: List<SubtitleResult> = emptyList(),
    val downloadingFileId: Long? = null,
    val message: UiText? = null,
    val hasSearched: Boolean = false,
)

@androidx.annotation.OptIn(UnstableApi::class)
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val manager: C0rePlayerManager,
    private val castManager: CastController,
    private val liveRepository: LiveRepository,
    private val vodRepository: VodRepository,
    private val progressDao: WatchProgressDao,
    private val contentResolver: ContentResolver,
    private val catchupUrlBuilder: CatchupUrlBuilder,
    private val preferences: UserPreferencesRepository,
    private val secureStorage: SecureStorage,
    private val openSubtitles: OpenSubtitlesClient,
    private val clock: Clock,
    private val crashReports: CrashReportStore,
    private val recordingController: RecordingController,
    private val recordingStore: RecordingStore,
    parentalSession: ParentalSession,
    private val profileRepository: ProfileRepository,
    private val hiddenCategories: HiddenCategories,
    val pipState: PictureInPictureState,
    private val miniPlayerState: MiniPlayerState,
    private val localNetwork: com.c0replayer.core.common.net.LocalNetworkGate,
    /** Nur für Texte der MediaSession-Metadaten (Benachrichtigung/Sperrbildschirm), die als fertige Strings benötigt werden. */
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    /** Senderliste für den schnellen Senderwechsel (ohne gesperrte Kategorien, solange der PIN-Tresor zu ist). */
    val zapChannels: StateFlow<List<Channel>> = combine(
        liveRepository.visibleChannels(),
        liveRepository.lockedCategoryIds(),
        parentalSession.unlocked,
        hiddenCategories.ids,
    ) { channels, locked, unlocked, hiddenIds ->
        val byPin = if (unlocked || locked.isEmpty()) channels else channels.filter { it.categoryId !in locked }
        KidsChannelGuard.filter(byPin, hiddenIds)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playback: StateFlow<PlayerUiState> = manager.state

    val settings: StateFlow<PlayerSettings> =
        preferences.playerSettings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerSettings())

    /** Expertenmodus: blendet u. a. den Statistik-Schalter im Player ein. */
    val expertMode: StateFlow<Boolean> = preferences.preferences.map { it.expertMode }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Statistik-Overlay-Daten; `null`, solange das Overlay aus ist. */
    val stats: StateFlow<PlaybackStats?> = manager.stats

    fun setStatsEnabled(enabled: Boolean) = manager.setStatsEnabled(enabled)

    val openSubtitlesKey: StateFlow<String?> =
        secureStorage.openSubtitlesApiKey.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val castAvailable: StateFlow<Boolean> = castManager.isAvailable
    val isCasting: StateFlow<Boolean> = castManager.isCasting
    val castError: StateFlow<CastError?> = castManager.lastError

    fun clearCastError() = castManager.clearError()

    /** Anbieterneutrale Cast-Schnittstelle für den Geräte-Dialog (siehe [LocalCastController]). */
    val castController: CastController get() = castManager

    private val _screen = MutableStateFlow(PlayerScreenState())
    val screen: StateFlow<PlayerScreenState> = _screen.asStateFlow()

    private val _subtitleSearch = MutableStateFlow(SubtitleSearchState())
    val subtitleSearch: StateFlow<SubtitleSearchState> = _subtitleSearch.asStateFlow()

    private var startedArgs: PlayerArgs? = null
    private val zapHistory = ZapHistory()

    /** Laufende Sendung je EPG-Sender für die Zap-Vorschau; nur im Main-Thread benutzt. */
    private class ZapNow(val title: String?, val validUntilMs: Long)
    private val zapNowCache = HashMap<String, ZapNow>()
    private val zapNowRequests = HashSet<String>()
    private var resolveJob: Job? = null
    private var epgJob: Job? = null

    /** Aktueller ExoPlayer der Engine (wechselt, wenn sich User-Agent/Referrer ändern). */
    val player: Player? get() = manager.player

    /** Startet die Wiedergabe für [args]; mehrfacher Aufruf mit denselben Argumenten ist wirkungslos. */
    fun start(args: PlayerArgs) {
        if (startedArgs == args) return
        startedArgs = args
        // Rückkehr aus dem Miniplayer: laufenden Stream übernehmen statt neu zu laden.
        if (PipLogic.canAdopt(miniPlayerState.activeTarget.value, args.toTarget(), manager.state.value.request != null)) {
            adoptRunning(args)
        } else {
            resolveAndPlay(args)
        }
    }

    private fun adoptRunning(args: PlayerArgs) {
        _screen.value = PlayerScreenState()
        if (args.channelId != 0L && args.programId == 0L) {
            viewModelScope.launch {
                val channel = try {
                    liveRepository.getChannel(args.channelId)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                } ?: return@launch
                zapHistory.onPlayed(channel.id)
                _screen.update { it.copy(channel = channel) }
                channel.epgChannelId?.let(::observeEpg)
            }
        }
    }

    fun initializeCast() = castManager.initialize()

    /** Zielsender für einen Wechsel um [step] (nur bei Live-Wiedergabe eines Senders). */
    fun zapTarget(step: Int): Channel? {
        val current = _screen.value.channel ?: return null
        if (startedArgs?.programId != 0L) return null
        return ChannelZap.neighbor(zapChannels.value, current.id, step)
    }

    /** Springt zum zuvor gespielten Sender zurück (nur Live mit Vorgänger). */
    fun recallLastChannel() {
        if (_screen.value.channel == null || startedArgs?.programId != 0L) return
        val id = zapHistory.recall() ?: return
        val args = PlayerArgs(channelId = id)
        startedArgs = args
        resolveAndPlay(args)
    }

    /**
     * Laufende Sendung des Zielsenders für die Zap-Vorschau. Liefert nur Bekanntes (Cache) und lädt sonst
     * asynchron nach; fehlt der Titel, zeigt die Vorschau nur den Sendernamen.
     */
    fun zapNowTitle(step: Int): String? {
        val target = zapTarget(step) ?: return null
        val epgId = target.epgChannelId?.takeIf { it.isNotBlank() } ?: return null
        val now = clock.nowMs()
        val cached = zapNowCache[epgId]
        if ((cached == null || cached.validUntilMs <= now) && zapNowRequests.add(epgId)) {
            viewModelScope.launch {
                try {
                    val program = liveRepository.nowPlaying(listOf(epgId), clock.nowMs())[epgId]
                    zapNowCache[epgId] = ZapNow(program?.title, program?.endMs ?: (clock.nowMs() + EPG_REFRESH_MS))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Vorschau ist optional.
                } finally {
                    zapNowRequests.remove(epgId)
                }
            }
        }
        return cached?.takeIf { it.validUntilMs > now }?.title
    }

    /** Schneller Senderwechsel: löst den Nachbarsender auf und startet ihn, ohne den Player zu verlassen. */
    fun zap(step: Int) {
        val target = zapTarget(step) ?: return
        val args = PlayerArgs(channelId = target.id)
        startedArgs = args
        resolveAndPlay(args)
    }

    private fun resolveAndPlay(args: PlayerArgs) {
        resolveJob?.cancel()
        epgJob?.cancel()
        _screen.value = PlayerScreenState(isResolving = true)
        resolveJob = viewModelScope.launch {
            val result = try {
                resolve(args)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                crashReports.record(e, fatal = false)
                Resolution.Failure(UiText.of(R.string.playerui_error_prepare, e::class.java.simpleName))
            }
            when (result) {
                is Resolution.Failure -> _screen.update { it.copy(isResolving = false, resolveError = result.message) }
                is Resolution.Ready -> {
                    result.liveChannel?.let { zapHistory.onPlayed(it.id) }
                    _screen.update {
                        it.copy(
                            isResolving = false,
                            resolveError = null,
                            channel = result.liveChannel,
                            previousChannelId = if (result.liveChannel != null) zapHistory.previousId else null,
                        )
                    }
                    try {
                        // Android 17: Vor dem ersten Zugriff auf lokale/Multicast-Ziele die Berechtigung erfragen (immer aus der sichtbaren Activity).
                        localNetwork.ensureFor(result.request.url)
                        manager.play(result.request)
                        miniPlayerState.setActiveTarget(args.toTarget())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Statt die App zu beenden: Fehler anzeigen und Bericht für "Kopieren" speichern.
                        crashReports.record(e, fatal = false)
                        _screen.update {
                            it.copy(
                                resolveError = UiText.of(
                                    R.string.playerui_error_start,
                                    e::class.java.simpleName,
                                    SensitiveDataRedactor.redact(e.message.orEmpty()).take(120),
                                ),
                            )
                        }
                        return@launch
                    }
                    result.liveChannel?.epgChannelId?.let(::observeEpg)
                }
            }
        }
    }

    private sealed interface Resolution {
        data class Ready(val request: PlaybackRequest, val liveChannel: Channel? = null) : Resolution
        data class Failure(val message: UiText) : Resolution
    }

    private suspend fun resolve(args: PlayerArgs): Resolution = when {
        Recording.idFromPlayerKey(args.progressKey) != null -> resolveRecording(Recording.idFromPlayerKey(args.progressKey)!!)
        args.channelId != 0L && args.programId == 0L -> resolveLive(args.channelId)
        args.channelId != 0L -> resolveCatchup(args.channelId, args.programId)
        args.vodId != 0L -> resolveMovie(args.vodId)
        args.episodeId != 0L -> resolveEpisode(args.episodeId)
        !args.progressKey.isNullOrBlank() -> resolveProgress(args.progressKey)
        else -> Resolution.Failure(UiText.of(R.string.playerui_error_no_content))
    }

    private suspend fun resolveLive(channelId: Long): Resolution {
        val channel = liveRepository.getChannel(channelId) ?: return Resolution.Failure(UiText.of(R.string.playerui_error_channel_not_found))
        if (KidsChannelGuard.isBlocked(channel, liveRepository.lockedCategoryIds().first(), profileRepository.activeProfile.first())) {
            return Resolution.Failure(UiText.of(R.string.playerui_error_kids_blocked))
        }
        val stream = contentResolver.resolvePlayback(channel.sourceId, channel.streamUrl) ?: return unresolvable()
        val request = PlaybackRequest(
            url = stream.url,
            title = channel.name,
            subtitle = channel.number?.let { appContext.getString(R.string.playerui_channel_number, it) },
            artworkUrl = channel.logoUrl,
            isLive = true,
            contentKey = WatchProgress.keyFor(ProgressType.LIVE, channel.id),
            progressType = ProgressType.LIVE,
            itemId = channel.id,
            userAgent = stream.userAgent,
            referrer = stream.referrer,
            persistedUrl = stream.persistentUrl ?: stream.url,
            alternatives = liveRepository.alternativesFor(channel).map { StreamAlternative(it.sourceId, it.streamUrl, it.name) },
        )
        return Resolution.Ready(request, liveChannel = channel)
    }

    private suspend fun resolveCatchup(channelId: Long, programId: Long): Resolution {
        val channel = liveRepository.getChannel(channelId) ?: return Resolution.Failure(UiText.of(R.string.playerui_error_channel_not_found))
        val program = liveRepository.program(programId) ?: return Resolution.Failure(UiText.of(R.string.playerui_error_program_not_found))
        // Der Sender trägt nur einen credential-freien Platzhalter; die Zugangsdaten (z. B. Xtream-Timeshift) werden
        // erst jetzt zur Laufzeit eingesetzt und nie gespeichert.
        val liveUrl = contentResolver.resolveUrl(channel.streamUrl) ?: return unresolvable()
        val url = catchupUrlBuilder.build(channel.copy(streamUrl = liveUrl), program.startMs, program.endMs, clock.nowMs())
            ?: return Resolution.Failure(UiText.of(R.string.playerui_error_no_catchup))
        val stream = contentResolver.resolvePlayback(channel.sourceId, url) ?: return unresolvable()
        val request = PlaybackRequest(
            url = stream.url,
            title = program.title,
            subtitle = "${channel.name} · ${formatAiring(program.startMs)}",
            artworkUrl = program.iconUrl ?: channel.logoUrl,
            isLive = false,
            contentKey = WatchProgress.keyFor(ProgressType.CATCHUP, program.id),
            progressType = ProgressType.CATCHUP,
            itemId = program.id,
            userAgent = stream.userAgent,
            referrer = stream.referrer,
            persistedUrl = channel.streamUrl,
        )
        return Resolution.Ready(request)
    }

    private suspend fun resolveMovie(vodId: Long): Resolution {
        val item = vodRepository.getItem(vodId) ?: return Resolution.Failure(UiText.of(R.string.playerui_error_movie_not_found))
        val url = item.streamUrl?.takeIf { it.isNotBlank() } ?: return Resolution.Failure(UiText.of(R.string.playerui_error_no_stream))
        val stream = contentResolver.resolvePlayback(item.sourceId, url) ?: return unresolvable()
        val request = PlaybackRequest(
            url = stream.url,
            title = item.title,
            subtitle = listOfNotNull(item.year?.toString(), item.genre).joinToString(" · ").ifEmpty { null },
            artworkUrl = item.backdropUrl ?: item.posterUrl,
            isLive = false,
            contentKey = WatchProgress.keyFor(ProgressType.MOVIE, item.id),
            progressType = ProgressType.MOVIE,
            itemId = item.id,
            userAgent = stream.userAgent,
            referrer = stream.referrer,
            persistedUrl = stream.persistentUrl ?: stream.url,
        )
        return Resolution.Ready(request)
    }

    private suspend fun resolveEpisode(episodeId: Long): Resolution {
        val episode = vodRepository.getEpisode(episodeId) ?: return Resolution.Failure(UiText.of(R.string.playerui_error_episode_not_found))
        val series = vodRepository.getItem(episode.seriesId)
        val stream = contentResolver.resolvePlayback(episode.sourceId, episode.streamUrl) ?: return unresolvable()
        val request = PlaybackRequest(
            url = stream.url,
            title = PlayerText.episodeTitle(series?.title, episode.season, episode.episode, episode.title),
            subtitle = series?.year?.toString(),
            artworkUrl = episode.thumbnailUrl ?: series?.backdropUrl ?: series?.posterUrl,
            isLive = false,
            contentKey = WatchProgress.keyFor(ProgressType.EPISODE, episode.id),
            progressType = ProgressType.EPISODE,
            itemId = episode.id,
            userAgent = stream.userAgent,
            referrer = stream.referrer,
            persistedUrl = stream.persistentUrl ?: stream.url,
        )
        return Resolution.Ready(request)
    }

    private suspend fun resolveProgress(key: String): Resolution {
        val progress = progressDao.get(preferences.activeProfileId.first(), key) ?: return resolveFromKey(key)
        return when (progress.type) {
            ProgressType.MOVIE -> resolveMovie(progress.itemId)
            ProgressType.EPISODE -> resolveEpisode(progress.itemId)
            ProgressType.LIVE -> resolveLive(progress.itemId)
            // Catch-up-URLs sind zeitgebunden und enthalten Zugangsdaten: nie gespeichert, sondern aus Sendung + Sender neu gebaut.
            ProgressType.CATCHUP -> resolveFromKey(key)
        }
    }

    /** Ohne gespeicherten Fortschritt (z. B. aus der Download-Liste): Schlüssel `"{type}:{id}"` selbst auswerten. */
    private suspend fun resolveFromKey(key: String): Resolution {
        val (type, id) = PlayerText.parseProgressKey(key) ?: return Resolution.Failure(UiText.of(R.string.playerui_error_entry_gone))
        return when (type) {
            ProgressType.MOVIE -> resolveMovie(id)
            ProgressType.EPISODE -> resolveEpisode(id)
            ProgressType.LIVE -> resolveLive(id)
            ProgressType.CATCHUP -> {
                val program = liveRepository.program(id) ?: return Resolution.Failure(UiText.of(R.string.playerui_error_program_not_found))
                val channel = liveRepository.channelForEpgId(program.epgChannelId)
                    ?: return Resolution.Failure(UiText.of(R.string.playerui_error_channel_not_found))
                resolveCatchup(channel.id, program.id)
            }
        }
    }

    private fun unresolvable() = Resolution.Failure(UiText.of(R.string.playerui_error_unresolvable))

    /** Lokale Aufnahme abspielen (Datei im App-Ordner); ohne Fortschrittsspeicherung und Trakt. */
    private suspend fun resolveRecording(id: String): Resolution {
        val recording = recordingStore.get(id)?.takeIf { it.isPlayable } ?: return Resolution.Failure(UiText.of(R.string.playerui_error_entry_gone))
        val file = recordingStore.mediaFile(recording).takeIf { it.exists() } ?: return Resolution.Failure(UiText.of(R.string.playerui_error_entry_gone))
        return Resolution.Ready(
            PlaybackRequest(
                url = android.net.Uri.fromFile(file).toString(),
                title = recording.title,
                subtitle = formatAiring(recording.startedAt),
                isLive = false,
            ),
        )
    }

    /** Läuft für den aktuellen Live-Sender eine Aufnahme? */
    val isRecording: StateFlow<Boolean> = combine(recordingController.active, _screen) { active, screen ->
        screen.channel?.id?.let { it in active } == true
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _recordingNotice = MutableStateFlow<Long?>(null)

    /** Geplantes Ende einer gerade gestarteten Aufnahme (für einen kurzen Hinweis); danach [consumeRecordingNotice]. */
    val recordingNotice: StateFlow<Long?> = _recordingNotice.asStateFlow()

    fun consumeRecordingNotice() {
        _recordingNotice.value = null
    }

    /**
     * Startet bzw. stoppt die Aufnahme des laufenden Live-Senders. Ende: Sendungsende laut EPG plus
     * Nachlauf, ohne EPG eine feste Höchstdauer. Aufgenommen wird die aktuell genutzte Stream-URL
     * (nach einem Failover also die Alternative).
     */
    fun toggleRecording() {
        val channel = _screen.value.channel ?: return
        if (recordingController.active.value.containsKey(channel.id)) {
            recordingController.stopChannel(channel.id)
            return
        }
        val request = manager.state.value.request?.takeIf { it.isLive } ?: return
        val now = clock.nowMs()
        val program = _screen.value.nowProgram?.takeIf { it.endMs > now }
        val endAt = program?.let { it.endMs + RECORDING_POST_ROLL_MS } ?: (now + RECORDING_DEFAULT_MS)
        recordingController.start(
            RecordingRequest(
                channelId = channel.id,
                title = program?.let { "${it.title} · ${channel.name}" } ?: channel.name,
                url = request.url,
                userAgent = request.userAgent,
                referrer = request.referrer,
                endAtMs = endAt,
            ),
        )
        _recordingNotice.value = endAt
    }

    private fun formatAiring(startMs: Long): String {
        val locale = appContext.resources.configuration.locales[0]
        return LocalizedTimeFormat.format(LocalizedTimeFormat.dateTime(locale), startMs)
    }

    /** Aktualisiert „Jetzt läuft“/„Danach“ für den Live-Sender, sobald eine Sendung endet (spätestens jede Minute). */
    private fun observeEpg(epgChannelId: String) {
        epgJob?.cancel()
        epgJob = viewModelScope.launch {
            while (isActive) {
                val now = clock.nowMs()
                val current = liveRepository.nowPlaying(listOf(epgChannelId), now)[epgChannelId]
                val upcoming = liveRepository.upcoming(epgChannelId, now, limit = 3).first()
                val nowProgram = current ?: upcoming.firstOrNull { it.isAiringAt(now) }
                val next = upcoming.firstOrNull { it.startMs >= (nowProgram?.endMs ?: now) && it.id != nowProgram?.id }
                _screen.update { it.copy(nowProgram = nowProgram, nextProgram = next) }
                val untilChange = (nowProgram?.endMs ?: (now + EPG_REFRESH_MS)) - now
                delay(untilChange.coerceIn(1_000L, EPG_REFRESH_MS))
            }
        }
    }

    // --- Steuerung ---
    fun togglePlayPause() = manager.togglePlayPause()
    fun seekBy(deltaMs: Long) = manager.seekBy(deltaMs)
    fun seekTo(positionMs: Long) {
        manager.seekTo(positionMs)
    }

    fun retry() {
        val args = startedArgs
        if (_screen.value.resolveError != null && args != null) resolveAndPlay(args) else manager.retry()
    }

    fun selectTrack(option: TrackOption) = manager.selectTrack(option)
    fun disableSubtitles() = manager.setSubtitlesEnabled(false)
    fun setAudioDelay(delayMs: Int) = manager.setAudioDelay(delayMs)

    fun setSubtitleDelay(delayMs: Long) = manager.setSubtitleDelay(delayMs)

    fun setNightMode(enabled: Boolean) = manager.setNightMode(enabled)

    // --- Wiedergabe-Menü ---
    /** `null` = Auto. */
    fun selectVideoQuality(option: VideoQualityOption?) = manager.selectVideoQuality(option)
    fun setPlaybackSpeed(speed: Float) = manager.setPlaybackSpeed(speed)
    fun startSleepTimer(minutes: Int) = manager.startSleepTimer(minutes)
    fun sleepAtEndOfItem() = manager.sleepAtEndOfItem()
    fun cancelSleepTimer() = manager.cancelSleepTimer()

    fun cycleAspectMode() {
        viewModelScope.launch { preferences.updatePlayer { it.copy(aspectMode = PlayerText.nextAspect(it.aspectMode)) } }
    }

    fun saveSubtitleStyle(style: SubtitleStyle) {
        viewModelScope.launch { preferences.updatePlayer { it.copy(subtitleStyle = style) } }
    }

    fun stopPlayback() {
        resolveJob?.cancel()
        epgJob?.cancel()
        manager.stop()
        miniPlayerState.setActiveTarget(null)
        startedArgs = null
    }

    // --- OpenSubtitles ---
    fun searchSubtitles(query: String, language: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _subtitleSearch.update { it.copy(message = UiText.of(R.string.playerui_subtitles_enter_query)) }
            return
        }
        viewModelScope.launch {
            _subtitleSearch.update { it.copy(isSearching = true, message = null) }
            val key = openSubtitlesKey.value ?: secureStorage.openSubtitlesApiKey.first()
            val languages = language.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            when (val result = openSubtitles.search(apiKey = key, query = trimmed, languages = languages)) {
                is AppResult.Success -> _subtitleSearch.update {
                    it.copy(
                        isSearching = false,
                        hasSearched = true,
                        results = result.data.sortedByDescending { r -> r.downloadCount },
                        message = if (result.data.isEmpty()) UiText.of(R.string.playerui_subtitles_none_found) else null,
                    )
                }
                is AppResult.Error -> _subtitleSearch.update {
                    it.copy(isSearching = false, hasSearched = true, results = emptyList(), message = UiText.Raw(result.message))
                }
            }
        }
    }

    /** Lokale Untertiteldatei (SAF) laden; MIME aus der Dateiendung (srt/ass/vtt/ttml, sonst SubRip). */
    fun addLocalSubtitle(uri: String, displayName: String?) {
        manager.addExternalSubtitle(
            ExternalSubtitle(
                uri = uri,
                mimeType = PlayerText.subtitleMimeType(displayName ?: uri),
                language = null,
                label = displayName?.takeIf { it.isNotBlank() },
            ),
        )
    }

    fun downloadSubtitle(result: SubtitleResult) {
        if (_subtitleSearch.value.downloadingFileId != null) return
        viewModelScope.launch {
            _subtitleSearch.update { it.copy(downloadingFileId = result.fileId, message = null) }
            val key = openSubtitlesKey.value ?: secureStorage.openSubtitlesApiKey.first()
            val token = secureStorage.openSubtitlesLogin()?.let { (user, password) ->
                openSubtitles.login(key, user, password).getOrNull()
            }
            when (val download = openSubtitles.download(key, result.fileId, token)) {
                is AppResult.Success -> {
                    val file = download.data
                    val name = file.fileName ?: result.fileName ?: result.release
                    manager.addExternalSubtitle(
                        ExternalSubtitle(
                            uri = file.link,
                            mimeType = PlayerText.subtitleMimeType(file.fileName ?: result.fileName ?: file.link),
                            language = result.language.ifBlank { null },
                            label = "OpenSubtitles · ${name.ifBlank { result.language }}",
                        ),
                    )
                    val loaded = file.remaining?.let { UiText.Plural(R.plurals.playerui_subtitles_loaded_remaining, it) }
                        ?: UiText.of(R.string.playerui_subtitles_loaded)
                    _subtitleSearch.update { it.copy(downloadingFileId = null, message = loaded) }
                }
                is AppResult.Error -> _subtitleSearch.update { it.copy(downloadingFileId = null, message = UiText.Raw(download.message)) }
            }
        }
    }

    override fun onCleared() {
        epgJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val EPG_REFRESH_MS = 60_000L

        /** Nachlauf nach Sendungsende (EPG-Zeiten sind oft ungenau). */
        const val RECORDING_POST_ROLL_MS = 5 * 60_000L

        /** Höchstdauer ohne EPG-Angabe. */
        const val RECORDING_DEFAULT_MS = 3 * 60 * 60_000L
    }
}
