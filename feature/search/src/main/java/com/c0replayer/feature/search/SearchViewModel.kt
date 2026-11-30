package com.c0replayer.feature.search

import com.c0replayer.core.common.text.UiText
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.database.repository.SearchRepository
import com.c0replayer.core.database.repository.VodRepository
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.SearchResults
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SearchStatus {
    /** Eingabe zu kurz: Es wird der Suchverlauf angezeigt. */
    data object Idle : SearchStatus
    data object Loading : SearchStatus
    data class Success(val results: SearchResults) : SearchStatus
    data object Error : SearchStatus
}

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.ALL,
    val status: SearchStatus = SearchStatus.Idle,
    /** Letzte erfolgreiche Ergebnisse, damit beim Nachtippen nichts flackert. */
    val lastResults: SearchResults? = null,
    val history: List<String> = emptyList(),
) {
    val showHistory: Boolean get() = SearchQuery.normalize(query) == null
    val sections: List<SearchSection> get() = lastResults?.let { SearchSections.build(it, filter) }.orEmpty()
    val counts: Map<SearchFilter, Int> get() = lastResults?.let(SearchSections::counts).orEmpty()
}

sealed interface SearchEvent {
    data class PlayChannel(val channelId: Long) : SearchEvent
    data class PlayCatchup(val channelId: Long, val programId: Long) : SearchEvent
    data class OpenVod(val vodId: Long) : SearchEvent
    data class Message(val text: UiText) : SearchEvent
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository,
    private val liveRepository: LiveRepository,
    private val preferences: UserPreferencesRepository,
    private val clock: Clock,
    private val vodRepository: VodRepository,
    profileRepository: ProfileRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** Vorbelegung aus dem Such-Deep-Link (Navigationsargument `query`). */
    private val query = MutableStateFlow(savedStateHandle.get<String>("query")?.take(MAX_PRESET_QUERY).orEmpty())
    private val filter = MutableStateFlow(SearchFilter.ALL)
    private val lastResults = MutableStateFlow<SearchResults?>(null)

    private val _events = Channel<SearchEvent>(Channel.BUFFERED)
    val events: Flow<SearchEvent> = _events.receiveAsFlow()

    /** Zählt „Erneut versuchen“; jede Erhöhung startet die aktuelle Suche neu. */
    private val retryTrigger = MutableStateFlow(0)

    /** Kinderprofil: Kategorien gesperrter Inhalte, deren Treffer nicht erscheinen dürfen. */
    private val hidden: Flow<Set<Long>> = combine(liveRepository.lockedCategoryIds(), profileRepository.activeProfile) { ids, profile ->
        ProfileFilter.hiddenCategoryIds(ids, profile)
    }.distinctUntilChanged()

    private suspend fun categoryOf(result: SearchResult): Long? = when (result.type) {
        SearchResultType.CHANNEL -> liveRepository.getChannel(result.id)?.categoryId
        SearchResultType.PROGRAM -> liveRepository.program(result.id)
            ?.let { liveRepository.channelForEpgId(it.epgChannelId)?.categoryId }
        SearchResultType.MOVIE, SearchResultType.SERIES -> vodRepository.getItem(result.id)?.categoryId
    }

    private val status: Flow<SearchStatus> = combine(
        query
            .map(SearchQuery::normalize)
            .debounce { normalized -> if (normalized == null) 0L else SearchQuery.DEBOUNCE_MS }
            .distinctUntilChanged(),
        retryTrigger,
        hidden,
    ) { normalized, _, hiddenIds -> normalized to hiddenIds }
        .flatMapLatest { (normalized, hiddenIds) ->
            if (normalized == null) {
                lastResults.value = null
                flowOf<SearchStatus>(SearchStatus.Idle)
            } else {
                flow<SearchStatus> {
                    emit(SearchStatus.Loading)
                    val result = try {
                        val results = SearchProfileFilter.apply(searchRepository.search(normalized, clock.nowMs()), hiddenIds, ::categoryOf)
                        lastResults.value = results
                        SearchStatus.Success(results)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        SearchStatus.Error
                    }
                    emit(result)
                }
            }
        }

    private val history: Flow<List<String>> = preferences.preferences.map { it.lastSearchQueries }.distinctUntilChanged()

    val uiState: StateFlow<SearchUiState> = combine(query, filter, status, lastResults, history) { q, f, s, last, h ->
        SearchUiState(query = q, filter = f, status = s, lastResults = last, history = h)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    /** Roh-Eingabe für das Textfeld (separat, damit Tippen nicht auf die kombinierte UI-State-Kette wartet). */
    val queryText: StateFlow<String> = query.asStateFlow()

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun clearQuery() {
        query.value = ""
        filter.value = SearchFilter.ALL
    }

    /** Wiederholt die aktuelle Suche nach einem Fehler. */
    fun retry() {
        retryTrigger.update { it + 1 }
    }

    fun selectFilter(value: SearchFilter) {
        filter.value = value
    }

    fun useHistoryEntry(entry: String) {
        query.value = entry
    }

    fun clearHistory() {
        viewModelScope.launch { preferences.clearSearchHistory() }
    }

    /** Explizites Absenden über die Tastatur speichert die Suche im Verlauf. */
    fun submit() {
        rememberQuery()
    }

    fun open(result: SearchResult) {
        rememberQuery()
        when (result.type) {
            SearchResultType.CHANNEL -> _events.trySend(SearchEvent.PlayChannel(result.id))
            SearchResultType.MOVIE, SearchResultType.SERIES -> _events.trySend(SearchEvent.OpenVod(result.id))
            SearchResultType.PROGRAM -> viewModelScope.launch { openProgram(result.id) }
        }
    }

    private suspend fun openProgram(programId: Long) {
        val program = liveRepository.program(programId)
        if (program == null) {
            _events.send(SearchEvent.Message(UiText.of(R.string.search_program_gone)))
            return
        }
        val channel = liveRepository.channelForEpgId(program.epgChannelId)
        if (channel == null) {
            _events.send(SearchEvent.Message(UiText.of(R.string.search_program_no_channel)))
            return
        }
        val catchupDays = if (channel.hasCatchup) channel.catchupDays else 0
        val event = when (ProgramActions.decide(program.startMs, program.endMs, clock.nowMs(), catchupDays)) {
            ProgramAction.WATCH_LIVE -> SearchEvent.PlayChannel(channel.id)
            ProgramAction.CATCHUP -> SearchEvent.PlayCatchup(channel.id, program.id)
            ProgramAction.UNAVAILABLE ->
                SearchEvent.Message(UiText.of(R.string.search_program_no_catchup, program.title, channel.name))
        }
        _events.send(event)
    }

    private fun rememberQuery() {
        val normalized = SearchQuery.normalize(query.value) ?: return
        viewModelScope.launch { preferences.addSearchQuery(normalized) }
    }
}

private const val MAX_PRESET_QUERY = 200
