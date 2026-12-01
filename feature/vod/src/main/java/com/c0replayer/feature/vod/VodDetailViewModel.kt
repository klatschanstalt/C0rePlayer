package com.c0replayer.feature.vod

import androidx.annotation.OptIn as AndroidXOptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.database.repository.VodRepository
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.core.model.ContentResolver
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.OfflineDownload
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.ResolvedStream
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.core.player.download.DownloadTarget
import com.c0replayer.core.player.download.OfflineDownloadManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Zustand des bedarfsweisen Nachladens von Staffeln/Episoden über die Quelle. */
enum class EpisodeLoadState { IDLE, LOADING, FAILED }

data class VodDetailUiState(
    val isLoading: Boolean = true,
    val item: VodItem? = null,
    val seasons: List<SeasonGroup> = emptyList(),
    val selectedSeason: Int? = null,
    val nextUp: Episode? = null,
    val progress: Map<String, WatchProgress> = emptyMap(),
    val downloads: Map<String, OfflineDownload> = emptyMap(),
    val episodeLoadState: EpisodeLoadState = EpisodeLoadState.IDLE,
    /** Kinderprofil: Inhalt liegt in einer gesperrten Kategorie und ist nicht abspielbar. */
    val isBlocked: Boolean = false,
) {
    val isSeries: Boolean get() = item?.kind == ContentKind.SERIES

    val movieKey: String? get() = item?.let { WatchProgress.keyFor(ProgressType.MOVIE, it.id) }

    val movieProgress: WatchProgress? get() = movieKey?.let(progress::get)?.takeIf { it.positionMs > 0 && !it.isCompleted }

    val movieDownload: OfflineDownload? get() = movieKey?.let(downloads::get)

    val episodesOfSelectedSeason: List<Episode>
        get() = seasons.firstOrNull { it.season == selectedSeason }?.episodes ?: seasons.firstOrNull()?.episodes.orEmpty()
}

private data class DetailContent(val item: VodItem?, val episodes: List<Episode>)

@AndroidXOptIn(UnstableApi::class)
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class VodDetailViewModel @Inject constructor(
    private val vodRepository: VodRepository,
    private val contentResolver: ContentResolver,
    private val downloadManager: OfflineDownloadManager,
    private val liveRepository: LiveRepository,
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val vodId = MutableStateFlow<Long?>(null)
    private val selectedSeason = MutableStateFlow<Int?>(null)
    private val episodeLoadState = MutableStateFlow(EpisodeLoadState.IDLE)
    private var episodeJob: Job? = null

    private val content: Flow<DetailContent> = vodId.filterNotNull().flatMapLatest { id ->
        combine(vodRepository.item(id), vodRepository.episodes(id)) { item, episodes -> DetailContent(item, episodes) }
    }

    private val progress: Flow<Map<String, WatchProgress>> = content
        .map { c ->
            when {
                c.item == null -> emptyList()
                c.item.kind == ContentKind.SERIES -> c.episodes.map(EpisodeMatrix::progressKey)
                else -> listOf(WatchProgress.keyFor(ProgressType.MOVIE, c.item.id))
            }
        }
        .distinctUntilChanged()
        .combine(profileRepository.activeProfile) { keys, profile -> keys to profile.id }
        .flatMapLatest { (keys, profileId) ->
            if (keys.isEmpty()) flowOf(emptyMap()) else vodRepository.progressFor(profileId, keys)
        }

    private val blocked: Flow<Boolean> = combine(
        content,
        liveRepository.lockedCategoryIds(),
        profileRepository.activeProfile,
    ) { c, locked, profile -> ProfileFilter.isBlocked(c.item?.categoryId, locked, profile) }

    private val downloads: Flow<Map<String, OfflineDownload>> =
        downloadManager.downloads.map { list -> list.associateBy { it.contentKey } }

    val uiState: StateFlow<VodDetailUiState> = combine(
        content,
        progress,
        downloads,
        selectedSeason,
        episodeLoadState,
        blocked,
    ) { values ->
        val c = values[0] as DetailContent
        @Suppress("UNCHECKED_CAST")
        val prog = values[1] as Map<String, WatchProgress>
        @Suppress("UNCHECKED_CAST")
        val dl = values[2] as Map<String, OfflineDownload>
        val season = values[3] as Int?
        val loadState = values[4] as EpisodeLoadState
        val isBlocked = values[5] as Boolean
        val groups = EpisodeMatrix.group(c.episodes)
        val next = EpisodeMatrix.nextUp(c.episodes, prog)
        VodDetailUiState(
            isLoading = false,
            item = c.item,
            seasons = groups,
            selectedSeason = season?.takeIf { s -> groups.any { it.season == s } } ?: EpisodeMatrix.defaultSeason(groups, next),
            nextUp = next,
            progress = prog,
            downloads = dl,
            episodeLoadState = loadState,
            isBlocked = isBlocked,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VodDetailUiState())

    /** Idempotent: wiederholte Aufrufe mit derselben ID (z. B. nach Rekomposition) lösen nichts erneut aus. */
    fun load(id: Long) {
        if (vodId.value == id) return
        vodId.value = id
        selectedSeason.value = null
        episodeLoadState.value = EpisodeLoadState.IDLE
        episodeJob?.cancel()
        episodeJob = viewModelScope.launch {
            val item = vodRepository.getItem(id) ?: return@launch
            if (item.kind == ContentKind.SERIES) refreshEpisodes(id)
        }
    }

    fun retryEpisodes() {
        val id = vodId.value ?: return
        episodeJob?.cancel()
        episodeJob = viewModelScope.launch { refreshEpisodes(id) }
    }

    private suspend fun refreshEpisodes(seriesId: Long) {
        episodeLoadState.value = EpisodeLoadState.LOADING
        val success = try {
            contentResolver.loadEpisodes(seriesId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
        episodeLoadState.value = if (success) EpisodeLoadState.IDLE else EpisodeLoadState.FAILED
    }

    fun selectSeason(season: Int) {
        selectedSeason.value = season
    }

    fun downloadMovie() {
        if (uiState.value.isBlocked) return
        val item = uiState.value.item ?: return
        val url = item.streamUrl ?: return
        enqueueResolved(item.sourceId, url) { resolved ->
            DownloadTarget(
                contentKey = WatchProgress.keyFor(ProgressType.MOVIE, item.id),
                title = item.title,
                url = resolved.persistentUrl ?: resolved.url,
                posterUrl = item.posterUrl,
                userAgent = resolved.userAgent,
                referrer = resolved.referrer,
            )
        }
    }

    fun downloadEpisode(episode: Episode) {
        if (uiState.value.isBlocked) return
        val series = uiState.value.item
        val title = listOfNotNull(series?.title, EpisodeMatrix.code(episode), episode.title.takeIf { it.isNotBlank() })
            .joinToString(" · ")
        enqueueResolved(episode.sourceId, episode.streamUrl) { resolved ->
            DownloadTarget(
                contentKey = EpisodeMatrix.progressKey(episode),
                title = title,
                url = resolved.persistentUrl ?: resolved.url,
                posterUrl = episode.thumbnailUrl ?: series?.posterUrl,
                userAgent = resolved.userAgent,
                referrer = resolved.referrer,
            )
        }
    }

    /** Löst URL und Quellen-Header (User-Agent/Referrer) auf, damit Downloads wie die Wiedergabe funktionieren. */
    private fun enqueueResolved(sourceId: Long, url: String, target: (ResolvedStream) -> DownloadTarget) {
        viewModelScope.launch {
            val resolved = try {
                contentResolver.resolvePlayback(sourceId, url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            } ?: run {
                // Platzhalter ohne auflösbare Zugangsdaten: nichts einreihen (der Download würde ohnehin scheitern).
                if (SourceUrls.isPlaceholder(url)) return@launch
                ResolvedStream(url)
            }
            downloadManager.enqueue(target(resolved))
        }
    }
}
