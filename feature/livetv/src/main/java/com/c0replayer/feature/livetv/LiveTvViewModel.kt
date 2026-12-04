package com.c0replayer.feature.livetv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.data.profile.HiddenCategories
import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.data.profile.ProfileSwitchController
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.datastore.ParentalSession
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.feature.livetv.epg.minuteTicks
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

const val FAVORITES_CATEGORY_ID = -1L

data class LiveTvUiState(
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: Long = FAVORITES_CATEGORY_ID,
    val lockedCategoryIds: Set<Long> = emptySet(),
    val unlocked: Boolean = false,
    val channels: List<Channel> = emptyList(),
    val nowPlaying: Map<String, EpgProgram> = emptyMap(),
    val nowMs: Long = 0,
    val isPinSet: Boolean = false,
    /** Noch keine Daten aus der Datenbank – „leer“ darf erst danach erscheinen. */
    val isLoading: Boolean = false,
    /** Laden ist fehlgeschlagen (z. B. Datenbankfehler); UI bietet „Erneut versuchen“. */
    val loadFailed: Boolean = false,
) {
    val selectionLocked: Boolean get() = selectedCategoryId in lockedCategoryIds && !unlocked
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LiveTvViewModel @Inject constructor(
    private val repository: LiveRepository,
    private val parentalSession: ParentalSession,
    private val clock: Clock,
    profileRepository: ProfileRepository,
    hiddenCategories: HiddenCategories,
) : ViewModel() {

    /** Profilwechsel (Avatar in der Top-Bar). */
    val profileSwitch = ProfileSwitchController(profileRepository, viewModelScope)

    private val selected = MutableStateFlow<Long?>(null)
    private val retry = MutableStateFlow(0)

    private val _pinRequest = MutableStateFlow<PinRequest?>(null)
    val pinRequest: StateFlow<PinRequest?> = _pinRequest.asStateFlow()

    private val profile = profileRepository.activeProfile
    private val hidden = hiddenCategories.ids
    private val categories = combine(repository.categories(), profile, hidden) { cats, p, hiddenIds ->
        ProfileFilter.visibleCategories(cats, p).filterNot { it.id in hiddenIds }
    }
    private val locked = repository.lockedCategoryIds()


    /** Ohne Auswahl: Favoriten, falls vorhanden – sonst die erste nicht gesperrte Kategorie. */
    private val selection = combine(selected, categories, repository.favorites(), locked) { sel, cats, favorites, lockedIds ->
        sel ?: if (favorites.isNotEmpty()) FAVORITES_CATEGORY_ID else cats.firstOrNull { it.id !in lockedIds }?.id ?: FAVORITES_CATEGORY_ID
    }

    private val channels = combine(selection, locked, parentalSession.unlocked, hidden) { sel, lockedIds, unlocked, hiddenIds ->
        ChannelQuery(sel, lockedIds, unlocked, hiddenIds)
    }.flatMapLatest { (sel, lockedIds, unlocked, hiddenIds) ->
        if (sel == FAVORITES_CATEGORY_ID) {
            repository.favorites().map { list ->
                LiveTvProfileFilter.channels(if (unlocked) list else list.filter { it.categoryId !in lockedIds }, hiddenIds)
            }
        } else if ((sel in lockedIds && !unlocked) || sel in hiddenIds) {
            flowOf(emptyList())
        } else {
            repository.channels(sel)
        }
    }

    /**
     * „Jetzt läuft“ samt Uhrzeit: tickt wie das EPG zu jeder vollen Minute (gemeinsame [minuteTicks]-Quelle),
     * sodass Fortschrittsbalken und laufende Sendung minütlich aktualisiert werden. Läuft nur, solange die UI sammelt.
     */
    private val nowPlaying = combine(channels, minuteTicks(clock::nowMs)) { list, now -> list to now }
        .mapLatest { (list, now) -> NowPlaying(repository.nowPlaying(list.mapNotNull { it.epgChannelId }, now), now) }

    val uiState: StateFlow<LiveTvUiState> = retry.flatMapLatest {
        combine(
            combine(categories, selection, locked, parentalSession.unlocked, parentalSession.isPinSet) { c, s, l, u, p -> Quint(c, s, l, u, p) },
            channels,
            nowPlaying,
        ) { meta, list, playing ->
            LiveTvUiState(
                categories = meta.categories,
                selectedCategoryId = meta.selected,
                lockedCategoryIds = meta.locked,
                unlocked = meta.unlocked,
                channels = list,
                nowPlaying = playing.programs,
                nowMs = playing.nowMs,
                isPinSet = meta.pinSet,
            )
        }.catch { error ->
            if (error is CancellationException) throw error
            emit(LiveTvUiState(loadFailed = true))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiveTvUiState(isLoading = true))

    fun retry() {
        retry.value++
    }

    fun selectCategory(category: Category?) {
        val id = category?.id ?: FAVORITES_CATEGORY_ID
        if (category != null && category.isLocked && !parentalSession.unlocked.value) {
            _pinRequest.value = PinRequest(targetCategoryId = id)
            return
        }
        selected.value = id
    }

    fun submitPin(pin: String) {
        val request = _pinRequest.value ?: return
        viewModelScope.launch {
            when (val result = parentalSession.unlock(pin)) {
                PinCheck.Success, PinCheck.NoPinSet -> {
                    _pinRequest.value = null
                    selected.value = request.targetCategoryId
                }
                else -> _pinRequest.value = request.copy(lastResult = result)
            }
        }
    }

    fun dismissPin() {
        _pinRequest.value = null
    }

    fun lockAgain() {
        parentalSession.lock()
        if (uiState.value.selectedCategoryId in uiState.value.lockedCategoryIds) selected.value = FAVORITES_CATEGORY_ID
    }

    fun toggleFavorite(channel: Channel) {
        viewModelScope.launch { repository.toggleFavorite(channel.id) }
    }

    data class PinRequest(val targetCategoryId: Long, val lastResult: PinCheck? = null)

    private data class ChannelQuery(val selection: Long, val locked: Set<Long>, val unlocked: Boolean, val hidden: Set<Long>)

    private data class NowPlaying(val programs: Map<String, EpgProgram>, val nowMs: Long)

    private data class Quint(val categories: List<Category>, val selected: Long, val locked: Set<Long>, val unlocked: Boolean, val pinSet: Boolean)
}
