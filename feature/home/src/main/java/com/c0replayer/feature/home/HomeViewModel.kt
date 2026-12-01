package com.c0replayer.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.data.profile.ProfileSwitchController
import com.c0replayer.core.data.recommendation.Recommender
import com.c0replayer.core.data.source.ActiveSourceRepository
import com.c0replayer.core.data.source.SourceSummary
import com.c0replayer.core.data.sync.SourceSyncRepository
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.database.repository.VodRepository
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ChannelProgram
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val hasSources: Boolean = false,
    val continueWatching: List<WatchProgress> = emptyList(),
    val liveEvents: List<ChannelProgram> = emptyList(),
    val upcomingEvents: List<ChannelProgram> = emptyList(),
    val favorites: List<Channel> = emptyList(),
    val newMovies: List<VodItem> = emptyList(),
    val newSeries: List<VodItem> = emptyList(),
    /** „Für dich“: lokale Empfehlungen; leer, solange es weniger als [Recommender.MIN_RESULTS] Treffer gibt. */
    val recommendations: List<VodItem> = emptyList(),
    val nowMs: Long = 0,
    /** Alle Quellen mit Kennzahlen (Playlist-Sheet) und die aktive Quelle (`null` = alle Playlists). */
    val sources: List<SourceSummary> = emptyList(),
    val activeSourceId: Long? = null,
    /** Laden ist fehlgeschlagen (z. B. Datenbankfehler); „Erneut versuchen“ startet die Abfragen neu. */
    val isError: Boolean = false,
) {
    val isEmpty: Boolean
        get() = continueWatching.isEmpty() && liveEvents.isEmpty() && upcomingEvents.isEmpty() &&
            favorites.isEmpty() && newMovies.isEmpty() && newSeries.isEmpty()

    val status: HomeStatus
        get() = when {
            isError -> HomeStatus.ERROR
            isLoading -> HomeStatus.LOADING
            !hasSources -> HomeStatus.NO_SOURCES
            isEmpty -> HomeStatus.EMPTY
            else -> HomeStatus.CONTENT
        }
}

/** Was der Startbildschirm zeigt; reine Ableitung aus [HomeUiState]. */
enum class HomeStatus { LOADING, ERROR, NO_SOURCES, EMPTY, CONTENT }

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val liveRepository: LiveRepository,
    private val vodRepository: VodRepository,
    sourceRepository: SourceRepository,
    private val clock: Clock,
    private val profileRepository: ProfileRepository,
    private val activeSourceRepository: ActiveSourceRepository,
    private val syncRepository: SourceSyncRepository,
) : ViewModel() {

    val syncStatus: StateFlow<SyncStatus> = syncRepository.status

    fun selectSource(id: Long?) {
        viewModelScope.launch { activeSourceRepository.setActiveSource(id) }
    }

    fun syncSource(id: Long) {
        viewModelScope.launch { syncRepository.sync(id) }
    }

    /** Profilwechsel (Avatar in der Top-Bar). */
    val profileSwitch = ProfileSwitchController(profileRepository, viewModelScope)

    /** Minütlicher Takt, damit "Jetzt live" und Fortschrittsbalken aktuell bleiben. */
    private val minuteTicker = flow {
        while (true) {
            emit(clock.nowMs())
            delay(60_000)
        }
    }

    /** Kinderprofil: Kategorien-IDs gesperrter Kategorien, deren Inhalte nirgends erscheinen dürfen. */
    private val hidden = combine(liveRepository.lockedCategoryIds(), profileRepository.activeProfile) { ids, profile ->
        ProfileFilter.hiddenCategoryIds(ids, profile)
    }

    private val events = combine(
        minuteTicker.flatMapLatest { now ->
            liveRepository.sportEvents(now, horizonMs = EVENT_HORIZON_MS, limit = 40)
        },
        hidden,
    ) { list, hiddenIds -> HomeProfileFilter.events(list, hiddenIds) }

    private val media = combine(
        combine(
            profileRepository.activeProfile.flatMapLatest { vodRepository.continueWatching(it.id) },
            liveRepository.favorites(),
            vodRepository.recentlyAdded(ContentKind.MOVIE),
            vodRepository.recentlyAdded(ContentKind.SERIES),
        ) { progress, favorites, movies, series -> Media(progress, favorites, movies, series) },
        hidden,
    ) { m, hiddenIds -> m to hiddenIds }
        .mapLatest { (m, hiddenIds) ->
            Media(
                progress = HomeProfileFilter.progress(m.progress, hiddenIds, ::categoryOf),
                favorites = HomeProfileFilter.channels(m.favorites, hiddenIds),
                movies = HomeProfileFilter.vod(m.movies, hiddenIds),
                series = HomeProfileFilter.vod(m.series, hiddenIds),
                recommendations = recommendationsFor(m, hiddenIds),
            )
        }

    private val retryTrigger = MutableStateFlow(0)

    val uiState: StateFlow<HomeUiState> = retryTrigger.flatMapLatest {
        combine(
            sourceRepository.sources(),
            events,
            media,
            activeSourceRepository.sources,
            activeSourceRepository.activeSourceId,
        ) { sources, eventList, m, summaries, activeId ->
            buildState(sources.isNotEmpty(), eventList, m).copy(sources = summaries, activeSourceId = activeId)
        }
            .onStart { emit(HomeUiState()) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(HomeUiState(isLoading = false, isError = true))
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** Startet alle Abfragen nach einem Fehler neu. */
    fun retry() {
        retryTrigger.update { it + 1 }
    }

    /** Entfernt einen Eintrag aus „Weiterschauen“ (Kontextmenü / langes Drücken). */
    fun removeFromContinueWatching(progress: WatchProgress) {
        viewModelScope.launch {
            vodRepository.removeProgress(profileRepository.activeProfile.first().id, progress.contentKey)
        }
    }

    /** Rein lokal: Genres/Kategorien der begonnenen Titel gewichten, ungesehene Titel derselben Genres vorschlagen. */
    private suspend fun recommendationsFor(m: Media, hiddenIds: Set<Long>): List<VodItem> {
        val watched = m.progress.mapNotNull { p ->
            when (p.type) {
                ProgressType.MOVIE -> vodRepository.getItem(p.itemId)
                ProgressType.EPISODE -> vodRepository.getEpisode(p.itemId)?.let { vodRepository.getItem(it.seriesId) }
                else -> null
            }
        }.distinctBy { it.id }
        if (watched.isEmpty()) return emptyList()
        val extra = Recommender.topCategories(watched).flatMap { vodRepository.byCategory(it).first() }
        val result = Recommender.recommend(watched, extra + m.movies + m.series, hiddenIds)
        return if (result.size >= Recommender.MIN_RESULTS) result else emptyList()
    }

    private suspend fun categoryOf(progress: WatchProgress): Long? = when (progress.type) {
        ProgressType.LIVE -> liveRepository.getChannel(progress.itemId)?.categoryId
        ProgressType.MOVIE -> vodRepository.getItem(progress.itemId)?.categoryId
        ProgressType.EPISODE -> vodRepository.getEpisode(progress.itemId)?.let { vodRepository.getItem(it.seriesId)?.categoryId }
        ProgressType.CATCHUP -> liveRepository.program(progress.itemId)
            ?.let { liveRepository.channelForEpgId(it.epgChannelId)?.categoryId }
    }

    private fun buildState(hasSources: Boolean, eventList: List<ChannelProgram>, m: Media): HomeUiState {
        val now = clock.nowMs()
        val (live, upcoming) = eventList.partition { it.program.isAiringAt(now) }
        return HomeUiState(
            isLoading = false,
            hasSources = hasSources,
            continueWatching = m.progress,
            liveEvents = live,
            upcomingEvents = upcoming,
            favorites = m.favorites,
            newMovies = m.movies,
            newSeries = m.series,
            recommendations = m.recommendations,
            nowMs = now,
        )
    }

    private data class Media(
        val progress: List<WatchProgress>,
        val favorites: List<Channel>,
        val movies: List<VodItem>,
        val series: List<VodItem>,
        val recommendations: List<VodItem> = emptyList(),
    )

    private companion object {
        const val EVENT_HORIZON_MS = 12 * 60 * 60 * 1000L
    }
}
