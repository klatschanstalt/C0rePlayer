package com.c0replayer.core.player.engine

import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.c0replayer.core.common.dispatchers.C0reDispatchers
import com.c0replayer.core.common.dispatchers.Dispatcher
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.database.dao.WatchProgressDao
import com.c0replayer.core.database.entity.asEntity
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.core.model.ChannelLayout
import com.c0replayer.core.model.ContentResolver
import com.c0replayer.core.model.DecoderMode
import com.c0replayer.core.model.FrameRateMode
import com.c0replayer.core.model.PlaybackAction
import com.c0replayer.core.model.PlaybackEvent
import com.c0replayer.core.model.PlaybackTracker
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.core.player.audio.AudioDelayProcessor
import com.c0replayer.core.player.download.OfflineDownloadManager
import com.c0replayer.core.player.network.MulticastLockHolder
import com.c0replayer.core.player.reconnect.ReconnectBackoff
import com.c0replayer.core.player.reconnect.RecoveryAction
import com.c0replayer.core.player.reconnect.RecoveryPolicy
import com.c0replayer.core.player.quality.PlaybackSpeed
import com.c0replayer.core.player.quality.VideoQualities
import com.c0replayer.core.player.quality.VideoTrackInfo
import com.c0replayer.core.player.reconnect.SmartReconnectLoadErrorPolicy
import com.c0replayer.core.player.sleep.SleepTimer
import com.c0replayer.core.player.stats.DeviceCapabilities
import com.c0replayer.core.player.stats.DeviceCapabilitiesProvider
import com.c0replayer.core.player.stats.PlaybackStats
import com.c0replayer.core.player.stats.StatsCollector
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Zentrale Wiedergabe-Engine. Hält genau einen Haupt-Player (überlebt Rotation, PiP und Split-Screen),
 * kümmert sich um Smart-Reconnects auf Player-Ebene, Audio-Delay, Spurwahl und das Speichern des
 * Wiedergabefortschritts.
 */
@UnstableApi
@Singleton
class C0rePlayerManager @Inject constructor(
    private val factory: PlayerFactory,
    private val preferences: UserPreferencesRepository,
    private val progressDao: WatchProgressDao,
    private val clock: Clock,
    private val playbackTracker: PlaybackTracker,
    private val contentResolver: ContentResolver,
    private val typeProbe: StreamTypeProbe,
    private val multicastLock: MulticastLockHolder,
    private val downloads: OfflineDownloadManager,
    private val capabilitiesProvider: DeviceCapabilitiesProvider,
    @Dispatcher(C0reDispatchers.Main) mainDispatcher: CoroutineDispatcher,
) {
    private val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
    private val backoff = ReconnectBackoff(jitterFraction = 0.1)

    private var built: PlayerFactory.Built? = null
    private var settings = PlayerSettings()
    private var reconnectJob: Job? = null
    private var tickerJob: Job? = null
    private var sleepJob: Job? = null
    private val sleepTimer = SleepTimer()

    /** Nutzerlautstaerke vor dem Ausblenden des Sleep-Timers (`null` = kein Ausblenden aktiv). */
    private var volumeBeforeFade: Float? = null

    /** Index der nächsten noch nicht versuchten Alternative in [PlaybackRequest.alternatives]. */
    private var nextAlternative = 0

    /** Hängt-Erkennung (Puffern, eingefrorene Position/Frames); wird pro [play] mit den Einstellungen neu angelegt. */
    private var watchdog = StallWatchdog(clock::nowMs)

    /** Zähler gerenderter Video-Frames des aktiven Video-Renderers (für die Erkennung eingefrorener Bilder). */
    @Volatile
    private var videoCounters: DecoderCounters? = null
    private val frameCounterListener = object : AnalyticsListener {
        override fun onVideoEnabled(eventTime: AnalyticsListener.EventTime, decoderCounters: DecoderCounters) {
            videoCounters = decoderCounters
        }

        override fun onVideoDisabled(eventTime: AnalyticsListener.EventTime, decoderCounters: DecoderCounters) {
            if (videoCounters === decoderCounters) videoCounters = null
        }
    }

    private val statsCollector = StatsCollector { format ->
        _state.update { it.copy(videoFrameRate = format.frameRate.coerceAtLeast(0f)) }
    }
    private var statsEnabled = false
    private var capabilities: DeviceCapabilities? = null
    private val _stats = MutableStateFlow<PlaybackStats?>(null)

    /** Statistik-Overlay; nur befüllt, solange [setStatsEnabled] aktiv ist (sonst `null`). */
    val stats: StateFlow<PlaybackStats?> = _stats.asStateFlow()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val _currentPlayer = MutableStateFlow<ExoPlayer?>(null)

    /**
     * Aktueller Haupt-Player als Flow. Die MediaSession beobachtet ihn, damit sie nie einen bereits
     * freigegebenen Player hält (z. B. nach [release] und erneutem [play]).
     */
    val currentPlayer: StateFlow<ExoPlayer?> = _currentPlayer.asStateFlow()

    /** Aktiver ExoPlayer für PlayerView/MediaSession; `null`, solange nichts abgespielt wurde. */
    val player: ExoPlayer? get() = built?.player

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) saveProgress()
            // Beim Puffern meldet ExoPlayer ebenfalls "nicht spielend" – nur echte Pausen an Trakt melden.
            val p = built?.player
            when {
                isPlaying -> track(PlaybackAction.START)
                p != null && !p.playWhenReady -> track(PlaybackAction.PAUSE)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update { it.copy(isBuffering = playbackState == Player.STATE_BUFFERING) }
            if (playbackState == Player.STATE_READY) {
                reconnectJob?.cancel()
                _state.update {
                    it.copy(reconnectAttempt = 0, errorMessage = null, failover = it.failover?.copy(inProgress = false))
                }
            }
            if (playbackState == Player.STATE_ENDED) {
                saveProgress(completed = true)
                track(PlaybackAction.STOP, completed = true)
                if (sleepTimer.atEndOfItem && !_state.value.isLive) finishSleepTimer()
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _state.update { it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height) }
        }

        override fun onTracksChanged(tracks: Tracks) {
            publishTracks(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            handleError(error)
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            built?.loudness?.attach(audioSessionId)
        }
    }

    suspend fun play(request: PlaybackRequest) {
        settings = preferences.playerSettings.first()
        val current = ensurePlayer(request.userAgent, request.referrer)
        reconnectJob?.cancel()
        saveProgress()
        track(PlaybackAction.STOP)

        var startPosition = request.startPositionMs
        if (!request.isLive && startPosition == 0L && request.contentKey != null) {
            progressDao.get(preferences.activeProfileId.first(), request.contentKey)?.takeIf { !it.completed }?.let { startPosition = it.positionMs }
        }

        nextAlternative = 0
        statsCollector.reset()
        current.compressor.enabled = settings.nightMode
        current.loudness.enabled = settings.loudnessNormalization
        current.loudness.dialogBoost = settings.dialogBoost
        current.downmix.enabled = settings.channelLayout == ChannelLayout.STEREO
        current.loudness.attach(current.player.audioSessionId)
        current.trackSelector.let { selector ->
            selector.parameters = selector.buildUponParameters().apply { applyTextAndChannelPreferences(settings) }.build()
        }
        watchdog = StallWatchdog(
            clock::nowMs,
            StallWatchdog.Config(maxAttempts = settings.maxReconnectAttempts.coerceAtLeast(1)),
        )
        current.player.setVideoChangeFrameRateStrategy(
            if (settings.frameRateMode == FrameRateMode.OFF) {
                C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF
            } else {
                C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS
            },
        )
        current.player.setPlaybackParameters(PlaybackParameters.DEFAULT)
        val previous = _state.value
        _state.value = PlayerUiState(
            request = request,
            sleepTimerEndsAtMs = previous.sleepTimerEndsAtMs, // Sleep-Timer bleibt beim Zappen aktiv
            sleepAtEndOfItem = previous.sleepAtEndOfItem && !request.isLive,
            isBuffering = true, // Spinner auch während der Typ-Erkennung
            audioDelayMs = settings.audioDelayMs,
            subtitlesEnabled = settings.subtitlesEnabled,
            nightMode = settings.nightMode,
        )
        val effective = request.copy(
            mimeType = resolveMimeType(request),
            offlineUri = offlineUriFor(request),
            resolvedArtworkUrl = resolveArtwork(request),
        )
        _state.update { it.copy(request = effective) }
        multicastLock.update(effective.url)
        current.player.setMediaItem(buildMediaItem(effective), if (request.isLive) C.TIME_UNSET else startPosition)
        current.player.prepare()
        current.player.playWhenReady = true
        startTicker()
    }

    /**
     * Vollständig heruntergeladene Inhalte liegen im Cache unter der credential-freien Platzhalter-URL; nur dann
     * wird diese statt der aufgelösten URL abgespielt (die Datenquellen-Kette löst sie bei Cache-Miss selbst auf).
     */
    private suspend fun resolveArtwork(request: PlaybackRequest): String? {
        val artwork = request.artworkUrl ?: return null
        if (!SourceUrls.isPlaceholder(artwork)) return null
        return try {
            contentResolver.resolveUrl(artwork)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun offlineUriFor(request: PlaybackRequest): String? {
        if (request.isLive) return null
        val stored = request.contentKey?.let { downloads.completedUriFor(it) } ?: return null
        return stored.takeIf { SourceUrls.isPlaceholder(it) }
    }

    /**
     * MIME-Typ für ExoPlayer: aus URL/Schema/Xtream-Muster ([StreamMimeResolver]), sonst ein kurzer
     * Content-Type-Abruf ([StreamTypeProbe]). Offline vorhandene Inhalte werden nie abgefragt.
     */
    private suspend fun resolveMimeType(request: PlaybackRequest): String? {
        StreamMimeResolver.resolve(request.url, request.mimeType, request.isLive)?.let { return it }
        request.mimeType?.takeIf { it.isNotBlank() }?.let { return it }
        val downloaded = request.contentKey?.let { downloads.completedUriFor(it) } != null
        if (downloaded) return null
        return typeProbe.probe(request.url, request.userAgent, request.referrer)
    }

    /**
     * Liefert den Haupt-Player. Ein vorhandener Player wird immer weiterverwendet – geänderte HTTP-Header
     * (User-Agent/Referrer) werden nur in seiner DataSource-Factory ausgetauscht und gelten für alle danach
     * geöffneten Verbindungen. So behalten MediaSession, PlayerView und PiP dieselbe Player-Instanz.
     */
    private fun ensurePlayer(userAgent: String?, referrer: String?): PlayerFactory.Built {
        built?.let { existing ->
            existing.httpHeaders.update(userAgent, referrer)
            return existing
        }
        return factory.build(settings, isLive = { _state.value.isLive }, userAgent = userAgent, referrer = referrer).also {
            it.player.addListener(listener)
            it.player.addAnalyticsListener(statsCollector)
            it.player.addAnalyticsListener(frameCounterListener)
            it.subtitleOffset.delayMs = _state.value.subtitleDelayMs
            built = it
            _currentPlayer.value = it.player
        }
    }

    fun buildMediaItem(request: PlaybackRequest): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(request.title)
            .setSubtitle(request.subtitle)
            .setArtworkUri((request.resolvedArtworkUrl ?: request.artworkUrl)?.toUri())
            .build()
        val subtitles = request.externalSubtitles.map { sub ->
            MediaItem.SubtitleConfiguration.Builder(sub.uri.toUri())
                .setMimeType(sub.mimeType)
                .setLanguage(sub.language)
                .setLabel(sub.label)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        }
        return MediaItem.Builder()
            .setUri(request.offlineUri ?: request.url)
            .setMediaId(request.contentKey ?: request.persistedUrl ?: request.url)
            .setMimeType(request.mimeType)
            .setMediaMetadata(metadata)
            .setSubtitleConfigurations(subtitles)
            .apply {
                if (request.isLive) {
                    setLiveConfiguration(MediaItem.LiveConfiguration.Builder().setMaxPlaybackSpeed(1.02f).build())
                }
            }
            .build()
    }

    /**
     * Fehler auf Player-Ebene (nachdem die Load-Error-Policy aufgegeben hat). [RecoveryPolicy] entscheidet:
     * Live wird mit exponentiellem Backoff am Live-Rand neu vorbereitet, VOD an der letzten Position; bei
     * dauerhaften Fehlern oder aufgebrauchten Versuchen wechselt Live auf einen alternativen Stream. Der
     * Player wird dabei nie freigegeben – Oberfläche, MediaSession und PiP bleiben bestehen.
     */
    private fun handleError(error: PlaybackException) {
        val current = built ?: return
        val state = _state.value
        val request = state.request
        val attempt = state.reconnectAttempt + 1
        val action = RecoveryPolicy.decide(
            errorCode = error.errorCode,
            permanentHttpFailure = SmartReconnectLoadErrorPolicy.permanentHttpResponseCode(error) != null,
            isLive = state.isLive,
            attempt = attempt,
            maxAttempts = settings.maxReconnectAttempts,
            smartReconnect = settings.smartReconnect,
            hasAlternative = request != null && nextAlternative < request.alternatives.size,
        )
        reconnectJob?.cancel()
        when (action) {
            RecoveryAction.GIVE_UP -> giveUp(error)
            RecoveryAction.FAILOVER -> reconnectJob = scope.launch { failover(error) }
            RecoveryAction.RECONNECT_LIVE_EDGE, RecoveryAction.RECONNECT_RESUME -> {
                val resumeAt = current.player.currentPosition
                _state.update { it.copy(reconnectAttempt = attempt, errorMessage = null) }
                reconnectJob = scope.launch {
                    delay(backoff.delayFor(attempt))
                    if (action == RecoveryAction.RECONNECT_LIVE_EDGE) {
                        current.player.seekToDefaultPosition()
                    } else {
                        current.player.seekTo(resumeAt)
                    }
                    current.player.prepare()
                    current.player.playWhenReady = true
                }
            }
        }
    }

    private fun giveUp(error: PlaybackException) = giveUp(describe(error))

    private fun giveUp(message: String) {
        _state.update {
            it.copy(errorMessage = message, reconnectAttempt = 0, failover = it.failover?.copy(inProgress = false))
        }
    }

    /**
     * Reaktion auf einen vom [StallWatchdog] erkannten Stillstand ohne Player-Fehler. Teilt sich Versuchsgrenze
     * ([PlayerSettings.maxReconnectAttempts]), Backoff und Failover-Kette mit [handleError]: Live wird mit
     * `seekToDefaultPosition` + `prepare` neu aufgebaut, VOD mit `prepare` an der aktuellen Position; sind die
     * Versuche aufgebraucht, wechselt Live auf eine Alternative, sonst erscheint die Fehlerkarte.
     */
    private fun handleStall(verdict: StallWatchdog.Verdict) {
        val current = built ?: return
        val state = _state.value
        if (reconnectJob?.isActive == true) return
        if (verdict.exhausted) {
            val request = state.request
            if (state.isLive && request != null && nextAlternative < request.alternatives.size) {
                reconnectJob = scope.launch { failover(null) }
            } else {
                giveUp("Wiedergabe hängt – keine Daten vom Stream")
            }
            return
        }
        val resumeAt = current.player.currentPosition
        val live = state.isLive
        _state.update { it.copy(reconnectAttempt = verdict.attempt, errorMessage = null) }
        reconnectJob = scope.launch {
            delay(verdict.delayMs)
            if (live) current.player.seekToDefaultPosition() else current.player.seekTo(resumeAt)
            current.player.prepare()
            current.player.playWhenReady = true
        }
    }

    private fun stallSample(p: ExoPlayer): StallWatchdog.Sample {
        val phase = when (p.playbackState) {
            Player.STATE_BUFFERING -> StallWatchdog.Phase.BUFFERING
            Player.STATE_READY -> StallWatchdog.Phase.READY
            else -> StallWatchdog.Phase.IDLE
        }
        val counters = videoCounters?.also { it.ensureUpdated() }
        // Nur bei sichtbarem Video: ohne Oberfläche (Hintergrund, PiP-Wechsel) steht das Bild legitim still.
        val videoActive = counters != null && p.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO) && p.surfaceSize != Size.ZERO
        return StallWatchdog.Sample(
            phase = phase,
            playWhenReady = p.playWhenReady,
            isLive = _state.value.isLive,
            positionMs = p.currentPosition,
            renderedFrames = counters?.renderedOutputBufferCount?.toLong() ?: 0L,
            videoActive = videoActive,
        )
    }

    private fun checkStall() {
        val p = built?.player ?: return
        val state = _state.value
        if (!settings.smartReconnect || state.isCasting || state.errorMessage != null || state.request == null) {
            watchdog.reset()
            return
        }
        watchdog.check(stallSample(p))?.let(::handleStall)
    }

    /**
     * Wechselt auf die nächste auflösbare Alternative (gleiche `tvg-id`). Titel, EPG und Fortschritts-
     * schlüssel bleiben die des ursprünglichen Senders; nur URL und HTTP-Header ändern sich.
     */
    private suspend fun failover(error: PlaybackException?) {
        val current = built ?: return
        val request = _state.value.request ?: return
        val alternatives = request.alternatives
        while (nextAlternative < alternatives.size) {
            val alternative = alternatives[nextAlternative++]
            val resolved = resolveAlternative(alternative) ?: continue
            val switched = request.copy(
                url = resolved.url, userAgent = resolved.userAgent, referrer = resolved.referrer, mimeType = null,
                persistedUrl = resolved.persistentUrl ?: resolved.url, offlineUri = null, resolvedArtworkUrl = request.resolvedArtworkUrl,
            )
            _state.update {
                it.copy(
                    request = switched,
                    reconnectAttempt = 0,
                    errorMessage = null,
                    failover = FailoverStatus(index = nextAlternative, total = alternatives.size, inProgress = true),
                )
            }
            val effective = switched.copy(mimeType = resolveMimeType(switched))
            _state.update { it.copy(request = effective) }
            current.httpHeaders.update(effective.userAgent, effective.referrer)
            multicastLock.update(effective.url)
            statsCollector.reset()
            current.player.setMediaItem(buildMediaItem(effective), C.TIME_UNSET)
            current.player.prepare()
            current.player.playWhenReady = true
            return
        }
        if (error != null) giveUp(error) else giveUp("Wiedergabe hängt – keine Daten vom Stream")
    }

    private suspend fun resolveAlternative(alternative: StreamAlternative) = try {
        contentResolver.resolvePlayback(alternative.sourceId, alternative.url)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null // nicht auflösbar (z. B. Stremio-Addon offline) → nächste Alternative
    }

    private fun describe(error: PlaybackException): String = when {
        settings.decoderMode == DecoderMode.HARDWARE_ONLY && isDecoderError(error.errorCode) ->
            "Kein Hardware-Decoder für dieses Video verfügbar (Einstellung „Nur Hardware“)"
        else -> describeByCode(error)
    }

    private fun isDecoderError(code: Int): Boolean =
        code == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            code == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED ||
            code == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
            code == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES

    private fun describeByCode(error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
            SmartReconnectLoadErrorPolicy.permanentHttpResponseCode(error)
                ?.let { "Stream nicht verfügbar (HTTP $it)" }
                ?: "Stream nicht verfügbar (HTTP-Fehler)"
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "Keine Verbindung zum Stream"
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED -> "Format wird vom Gerät nicht unterstützt"
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> "Container-Format nicht unterstützt"
        else -> "Wiedergabefehler (${error.errorCodeName})"
    }

    fun retry() {
        val current = built ?: return
        // Manueller Neustart: alle Alternativen dürfen erneut versucht werden.
        nextAlternative = 0
        _state.update { it.copy(errorMessage = null, reconnectAttempt = 0) }
        if (_state.value.isLive) current.player.seekToDefaultPosition()
        current.player.prepare()
        current.player.playWhenReady = true
    }

    fun togglePlayPause() {
        val p = player ?: return
        if (p.isPlaying) p.pause() else p.play()
    }

    fun pause() = player?.pause()
    fun resume() = player?.play()

    fun seekBy(deltaMs: Long) {
        val p = player ?: return
        val duration = p.duration.takeIf { it != C.TIME_UNSET } ?: Long.MAX_VALUE
        p.seekTo((p.currentPosition + deltaMs).coerceIn(0, duration))
    }

    fun seekTo(positionMs: Long) = player?.seekTo(positionMs.coerceAtLeast(0))

    fun setVolume(volume: Float) {
        player?.volume = volume.coerceIn(0f, 1f)
    }

    /** Audio-Delay live anpassen (-2000 … +2000 ms) und als Präferenz speichern. */
    /** Untertitel-Versatz der laufenden Sitzung (live, nicht gespeichert – wie `sub-delay` auf dem Desktop). */
    fun setSubtitleDelay(delayMs: Long) {
        val clamped = com.c0replayer.core.player.text.SubtitleOffset.clamp(delayMs)
        built?.subtitleOffset?.delayMs = clamped
        _state.update { it.copy(subtitleDelayMs = clamped) }
    }

    fun setAudioDelay(delayMs: Int) {
        val clamped = delayMs.coerceIn(AudioDelayProcessor.MIN_DELAY_MS, AudioDelayProcessor.MAX_DELAY_MS)
        built?.audioDelay?.delayMs = clamped
        _state.update { it.copy(audioDelayMs = clamped) }
        scope.launch { preferences.setAudioDelay(clamped) }
    }

    /** Nachtmodus (Dynamikkompression) live umschalten und als Präferenz speichern. */
    fun setNightMode(enabled: Boolean) {
        built?.compressor?.enabled = enabled
        _state.update { it.copy(nightMode = enabled) }
        scope.launch { preferences.updatePlayer { it.copy(nightMode = enabled) } }
    }

    fun selectTrack(option: TrackOption) {
        val current = built ?: return
        val group = current.player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        val trackType = group.type
        current.trackSelector.parameters = current.trackSelector.buildUponParameters()
            .setTrackTypeDisabled(trackType, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        if (trackType == C.TRACK_TYPE_TEXT) _state.update { it.copy(subtitlesEnabled = true) }
    }

    /** `null` = Auto (adaptiv), sonst feste Videospur per [TrackSelectionOverride]. */
    fun selectVideoQuality(option: VideoQualityOption?) {
        val current = built ?: return
        if (option == null) {
            current.trackSelector.parameters = current.trackSelector.buildUponParameters()
                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                .build()
            _state.update { it.copy(qualityAuto = true) }
            return
        }
        val group = current.player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        if (group.type != C.TRACK_TYPE_VIDEO) return
        current.trackSelector.parameters = current.trackSelector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        _state.update { it.copy(qualityAuto = false) }
    }

    /** Wiedergabegeschwindigkeit 0,25x..3x; bei Live wirkungslos (1x). */
    fun setPlaybackSpeed(speed: Float) {
        val p = player ?: return
        val applied = PlaybackSpeed.clamp(speed, _state.value.isLive)
        p.setPlaybackSpeed(applied)
        _state.update { it.copy(playbackSpeed = applied) }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimer.startIn(minutes, clock.nowMs())
        restoreFadeVolume()
        _state.update { it.copy(sleepTimerEndsAtMs = sleepTimer.endsAtMs, sleepAtEndOfItem = false) }
        sleepJob?.cancel()
        sleepJob = scope.launch {
            while (isActive) {
                val now = clock.nowMs()
                val p = built?.player
                if (p != null && sleepTimer.isFading(now)) {
                    val base = volumeBeforeFade ?: p.volume.also { volumeBeforeFade = it }
                    p.volume = base * sleepTimer.fadeVolumeFactor(now)
                }
                if (sleepTimer.isExpired(now)) {
                    finishSleepTimer()
                    break
                }
                delay(250)
            }
        }
    }

    /** Pausiert am Ende der Folge/des Films (nur VOD; bei Live wirkungslos). */
    fun sleepAtEndOfItem() {
        if (_state.value.isLive) return
        cancelSleepTimer()
        sleepTimer.startAtEndOfItem()
        _state.update { it.copy(sleepAtEndOfItem = true) }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        sleepTimer.cancel()
        restoreFadeVolume()
        _state.update { it.copy(sleepTimerEndsAtMs = null, sleepAtEndOfItem = false) }
    }

    private fun finishSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        built?.player?.pause()
        restoreFadeVolume()
        sleepTimer.cancel()
        _state.update { it.copy(sleepTimerEndsAtMs = null, sleepAtEndOfItem = false) }
    }

    private fun restoreFadeVolume() {
        volumeBeforeFade?.let { built?.player?.volume = it }
        volumeBeforeFade = null
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        val selector: DefaultTrackSelector = built?.trackSelector ?: return
        selector.parameters = selector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
            .apply { if (!enabled) clearOverridesOfType(C.TRACK_TYPE_TEXT) }
            .build()
        _state.update { it.copy(subtitlesEnabled = enabled) }
        scope.launch { preferences.updatePlayer { it.copy(subtitlesEnabled = enabled) } }
    }

    /**
     * Fügt eine extern geladene Untertiteldatei (z. B. von OpenSubtitles) zum laufenden Inhalt hinzu.
     * Das aktuelle MediaItem wird mit ergänzter SubtitleConfiguration ersetzt, die Position bleibt erhalten
     * (`resetPosition = false`) – kein erneutes [play], kein Trakt-STOP/START, kein Sprung zum Live-Rand.
     */
    fun addExternalSubtitle(subtitle: ExternalSubtitle) {
        val request = _state.value.request ?: return
        val p = built?.player ?: return
        if (p.mediaItemCount == 0) return
        val updated = request.copy(externalSubtitles = request.externalSubtitles + subtitle)
        _state.update { it.copy(request = updated) }
        p.setMediaItem(buildMediaItem(updated), /* resetPosition = */ false)
        setSubtitlesEnabled(true)
    }

    private fun publishTracks(tracks: Tracks) {
        val audio = mutableListOf<TrackOption>()
        val text = mutableListOf<TrackOption>()
        tracks.groups.forEachIndexed { groupIndex, group ->
            val kind = when (group.type) {
                C.TRACK_TYPE_AUDIO -> TrackKind.AUDIO
                C.TRACK_TYPE_TEXT -> TrackKind.TEXT
                else -> return@forEachIndexed
            }
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                val language = format.language?.takeIf { it != C.LANGUAGE_UNDETERMINED }
                val label = format.label
                    ?: language?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()).ifBlank { it } }
                    ?: "Spur ${i + 1}"
                val details = buildList {
                    if (kind == TrackKind.AUDIO && format.channelCount > 0) add(channelLabel(format.channelCount))
                    format.sampleMimeType?.substringAfter('/')?.uppercase()?.let(::add)
                }.joinToString(" · ")
                val option = TrackOption(
                    kind = kind, groupIndex = groupIndex, trackIndex = i,
                    label = if (details.isEmpty()) label else "$label ($details)",
                    language = language, isSelected = group.isTrackSelected(i), isSupported = group.isTrackSupported(i),
                )
                if (kind == TrackKind.AUDIO) audio += option else text += option
            }
        }
        val videoInfos = mutableListOf<VideoTrackInfo>()
        tracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type != C.TRACK_TYPE_VIDEO) return@forEachIndexed
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                videoInfos += VideoTrackInfo(
                    groupIndex = groupIndex, trackIndex = i, width = format.width, height = format.height,
                    bitrate = format.bitrate.coerceAtLeast(0), isSupported = group.isTrackSupported(i),
                    isSelected = group.isTrackSelected(i),
                )
            }
        }
        val qualities = VideoQualities.options(videoInfos)
        _state.update { it.copy(audioTracks = audio, textTracks = text, videoQualities = qualities) }
    }

    private fun channelLabel(channels: Int) = when (channels) {
        1 -> "Mono"
        2 -> "Stereo"
        6 -> "5.1"
        8 -> "7.1"
        else -> "${channels}ch"
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var ticks = 0
            while (isActive) {
                built?.player?.let { p ->
                    _state.update {
                        it.copy(
                            positionMs = p.currentPosition,
                            durationMs = p.duration.takeIf { d -> d != C.TIME_UNSET } ?: 0,
                            bufferedPositionMs = p.bufferedPosition,
                        )
                    }
                }
                if (statsEnabled) publishStats()
                checkStall()
                if (++ticks % 20 == 0) saveProgress() // alle ~10 s
                delay(500)
            }
        }
    }

    /** Schaltet die Erfassung für das Statistik-Overlay ein/aus (Aktualisierung im 500-ms-Takt des Tickers). */
    fun setStatsEnabled(enabled: Boolean) {
        statsEnabled = enabled
        if (!enabled) {
            _stats.value = null
            return
        }
        publishStats()
        if (capabilities == null) {
            scope.launch {
                capabilities = capabilitiesProvider.get()
                if (statsEnabled) publishStats()
            }
        }
    }

    private fun publishStats() {
        val p = built?.player ?: return
        _stats.value = statsCollector.snapshot(bufferedMs = p.totalBufferedDuration, capabilities = capabilities)
    }

    private fun saveProgress(completed: Boolean = false) {
        val p = built?.player ?: return
        val request = _state.value.request ?: return
        val key = request.contentKey ?: return
        val type = request.progressType ?: return
        if (request.isLive) return
        val duration = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: return
        val position = if (completed) duration else p.currentPosition
        if (position < 5_000 && !completed) return
        val progress = WatchProgress(
            contentKey = key, type = type, itemId = request.itemId, title = request.title,
            posterUrl = request.artworkUrl, streamUrl = request.persistedUrl ?: request.url, positionMs = position,
            durationMs = duration, updatedAt = clock.nowMs(),
        )
        scope.launch { progressDao.upsert(progress.asEntity(preferences.activeProfileId.first())) }
    }

    fun stop() {
        cancelSleepTimer()
        saveProgress()
        track(PlaybackAction.STOP)
        reconnectJob?.cancel()
        tickerJob?.cancel()
        player?.stop()
        multicastLock.release()
        _state.value = PlayerUiState()
    }

    private fun release(target: PlayerFactory.Built) {
        target.player.removeListener(listener)
        target.player.removeAnalyticsListener(statsCollector)
        target.player.removeAnalyticsListener(frameCounterListener)
        videoCounters = null
        target.loudness.release()
        target.player.release()
    }

    fun release() {
        stop()
        built?.let { release(it) }
        built = null
        _currentPlayer.value = null
    }

    /** Meldet Start/Pause/Stop von Filmen und Episoden an den [PlaybackTracker] (z. B. Trakt). */
    private fun track(action: PlaybackAction, completed: Boolean = false) {
        val request = _state.value.request ?: return
        val type = request.progressType?.takeIf { it == ProgressType.MOVIE || it == ProgressType.EPISODE } ?: return
        val p = built?.player ?: return
        val duration = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: return
        val percent = if (completed) 100.0 else p.currentPosition * 100.0 / duration
        val event = PlaybackEvent(type, request.itemId, action, percent)
        scope.launch { playbackTracker.onPlaybackEvent(event) }
    }

    /** Wird vom CastManager genutzt, um die lokale Wiedergabe beim Session-Wechsel zu pausieren/fortzusetzen. */
    fun setCasting(casting: Boolean) = _state.update { it.copy(isCasting = casting) }
}
