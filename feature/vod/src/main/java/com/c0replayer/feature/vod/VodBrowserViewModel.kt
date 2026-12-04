package com.c0replayer.feature.vod

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.c0replayer.core.data.profile.HiddenCategories
import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.data.profile.ProfileSwitchController
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.database.repository.ActiveSourceIdSource
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.database.repository.VodRepository
import com.c0replayer.core.datastore.ParentalSession
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.core.model.VodItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class VodBrowserUiState(
    val kind: ContentKind = ContentKind.MOVIE,
    val categories: List<Category> = emptyList(),
    /** Alle gesperrten Kategorien (für das Schloss-Symbol), unabhängig vom Tresor-Zustand. */
    val lockedCategoryIds: Set<Long> = emptySet(),
    /** PIN-Tresor in dieser Sitzung entsperrt (gemeinsam mit Live-TV). */
    val unlocked: Boolean = false,
    val selection: VodSelection = VodSelection.New,
    /** Kategorien/Sperren sind noch nicht geladen. Die Titel selbst kommen seitenweise über [VodBrowserViewModel.items]. */
    val isLoading: Boolean = true,
) {
    val selectionLocked: Boolean
        get() = VodBrowserFilter.isLocked(selection, VodBrowserFilter.effectiveLocked(lockedCategoryIds, unlocked))
}

private data class BrowserContent(
    val visible: List<Category>,
    val restrictedIds: Set<Long>,
    /** Wirksam gesperrt (leer, wenn der PIN-Tresor entsperrt ist). */
    val lockedIds: Set<Long>,
    val allLockedIds: Set<Long>,
    val unlocked: Boolean,
)

data class VodPinRequest(val categoryId: Long, val lastResult: PinCheck? = null)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class VodBrowserViewModel @Inject constructor(
    private val vodRepository: VodRepository,
    private val liveRepository: LiveRepository,
    private val parentalSession: ParentalSession,
    private val profileRepository: ProfileRepository,
    private val hiddenCategories: HiddenCategories,
    private val activeSource: ActiveSourceIdSource,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** Profilwechsel (Avatar in der Top-Bar). */
    val profileSwitch = ProfileSwitchController(profileRepository, viewModelScope)

    private val _pinRequest = MutableStateFlow<VodPinRequest?>(null)
    val pinRequest: StateFlow<VodPinRequest?> = _pinRequest.asStateFlow()

    /** Fester Typ dieser Seite (Filme bzw. Serien), aus dem Navigationsargument `kind`. */
    private val kind = MutableStateFlow(VodBrowserKinds.parse(savedStateHandle.get<String>(KIND_ARG)))
    private val selections = MutableStateFlow<Map<ContentKind, VodSelection>>(emptyMap())

    private val content: Flow<BrowserContent> = kind.flatMapLatest { k ->
        // combine() ist typisiert nur bis fünf Flows: Kategorien vorab bündeln.
        val categories = combine(
            liveRepository.categories(k),
            liveRepository.categories(k, includeHidden = true),
        ) { visible, all -> visible to all }
        combine(
            categories,
            liveRepository.lockedCategoryIds(),
            parentalSession.unlocked,
            profileRepository.activeProfile,
            hiddenCategories.ids,
        ) { (visible, all), locked, unlocked, profile, hiddenIds ->
            val effective = VodBrowserFilter.effectiveLocked(locked, unlocked)
            val restricted = VodBrowserFilter.restrictedForProfile(VodBrowserFilter.restrictedCategoryIds(all, effective), hiddenIds)
            BrowserContent(ProfileFilter.visibleCategories(visible, profile).filterNot { it.id in hiddenIds }, restricted, effective, locked, unlocked)
        }
    }

    private val selection: Flow<VodSelection> = combine(kind, selections, content) { k, map, c ->
        VodBrowserFilter.sanitize(map[k] ?: VodSelection.New, c.visible)
    }.distinctUntilChanged()

    /** Titel des Rasters seitenweise (Room-PagingSource), überlebt Konfigurationswechsel über [cachedIn]. */
    val items: Flow<PagingData<VodItem>> = combine(
        combine(kind, selection, content) { k, sel, c -> VodBrowserFilter.pageQuery(k, sel, c.restrictedIds, c.lockedIds) },
        // Bei Wechsel der aktiven Playlist wird der Pager neu aufgebaut (die Quelle liest currentSourceId je Fabrik-Aufruf).
        activeSource.activeSourceId.distinctUntilChanged(),
    ) { query, sourceId -> query to sourceId }
        .distinctUntilChanged()
        .flatMapLatest { (query, _) ->
            if (query == null) {
                flowOf(PagingData.empty<VodItem>())
            } else {
                Pager(PagingConfig(pageSize = PAGE_SIZE, prefetchDistance = PAGE_SIZE / 2, enablePlaceholders = false)) {
                    vodRepository.pagingSource(query)
                }.flow.map { page -> page.map { it.asModel() } }
            }
        }
        .cachedIn(viewModelScope)

    val uiState: StateFlow<VodBrowserUiState> = combine(kind, content, selection) { k, c, sel ->
        VodBrowserUiState(
            kind = k,
            categories = c.visible,
            lockedCategoryIds = c.allLockedIds,
            unlocked = c.unlocked,
            selection = sel,
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VodBrowserUiState())

    /** Gesperrte Kategorie gewählt und Tresor zu → PIN abfragen, sonst direkt auswählen. */
    fun select(selection: VodSelection) {
        val state = uiState.value
        if (selection is VodSelection.InCategory && selection.categoryId in state.lockedCategoryIds && !state.unlocked) {
            _pinRequest.value = VodPinRequest(selection.categoryId)
        }
        selections.value = selections.value + (kind.value to selection)
    }

    fun requestUnlock() {
        val selection = uiState.value.selection as? VodSelection.InCategory ?: return
        _pinRequest.value = VodPinRequest(selection.categoryId)
    }

    fun submitPin(pin: String) {
        val request = _pinRequest.value ?: return
        viewModelScope.launch {
            when (val result = parentalSession.unlock(pin)) {
                PinCheck.Success, PinCheck.NoPinSet -> _pinRequest.value = null
                else -> _pinRequest.value = request.copy(lastResult = result)
            }
        }
    }

    fun dismissPin() {
        _pinRequest.value = null
    }

    fun lockAgain() = parentalSession.lock()

    companion object {
        /** Name des Navigationsarguments (Property-Name der Route im App-Modul). */
        const val KIND_ARG = "kind"
        private const val PAGE_SIZE = 60
    }
}

/** Reine Auswertung des Navigationsarguments (JVM-testbar). */
object VodBrowserKinds {
    /** `SERIES` ergibt Serien, alles andere (auch fehlend) Filme. */
    fun parse(arg: String?): ContentKind =
        if (arg.equals(ContentKind.SERIES.name, ignoreCase = true)) ContentKind.SERIES else ContentKind.MOVIE
}
