package com.c0replayer.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.database.repository.VodRepository
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ChannelProgram
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val isLoading: Boolean = true,
    val hasSources: Boolean = false,
    val continueWatching: List<WatchProgress> = emptyList(),
    val liveEvents: List<ChannelProgram> = emptyList(),
    val upcomingEvents: List<ChannelProgram> = emptyList(),
    val favorites: List<Channel> = emptyList(),
    val newMovies: List<VodItem> = emptyList(),
    val newSeries: List<VodItem> = emptyList(),
    val nowMs: Long = 0,
) {
    val isEmpty: Boolean
        get() = continueWatching.isEmpty() && liveEvents.isEmpty() && upcomingEvents.isEmpty() &&
            favorites.isEmpty() && newMovies.isEmpty() && newSeries.isEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    liveRepository: LiveRepository,
    vodRepository: VodRepository,
    sourceRepository: SourceRepository,
    private val clock: Clock,
) : ViewModel() {

    /** Minütlicher Takt, damit "Jetzt live" und Fortschrittsbalken aktuell bleiben. */
    private val minuteTicker = flow {
        while (true) {
            emit(clock.nowMs())
            delay(60_000)
        }
    }

    private val events = minuteTicker.flatMapLatest { now ->
        liveRepository.sportEvents(now, horizonMs = EVENT_HORIZON_MS, limit = 40)
    }

    private val media = combine(
        vodRepository.continueWatching(),
        liveRepository.favorites(),
        vodRepository.recentlyAdded(ContentKind.MOVIE),
        vodRepository.recentlyAdded(ContentKind.SERIES),
    ) { progress, favorites, movies, series -> Media(progress, favorites, movies, series) }

    val uiState: StateFlow<HomeUiState> = combine(
        sourceRepository.sources(),
        events,
        media,
    ) { sources, eventList, m ->
        val now = clock.nowMs()
        val (live, upcoming) = eventList.partition { it.program.isAiringAt(now) }
        HomeUiState(
            isLoading = false,
            hasSources = sources.isNotEmpty(),
            continueWatching = m.progress,
            liveEvents = live,
            upcomingEvents = upcoming,
            favorites = m.favorites,
            newMovies = m.movies,
            newSeries = m.series,
            nowMs = now,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    private data class Media(
        val progress: List<WatchProgress>,
        val favorites: List<Channel>,
        val movies: List<VodItem>,
        val series: List<VodItem>,
    )

    private companion object {
        const val EVENT_HORIZON_MS = 12 * 60 * 60 * 1000L
    }
}
