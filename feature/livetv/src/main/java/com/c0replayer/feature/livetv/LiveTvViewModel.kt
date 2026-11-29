package com.c0replayer.feature.livetv

import com.c0replayer.core.datastore.ParentalSession
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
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
) {
    val selectionLocked: Boolean get() = selectedCategoryId in lockedCategoryIds && !unlocked
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LiveTvViewModel @Inject constructor(
    private val repository: LiveRepository,
    private val parentalSession: ParentalSession,
    private val clock: Clock,
) : ViewModel() {

    private val selected = MutableStateFlow<Long?>(null)
    private val nowPlaying = MutableStateFlow<Map<String, EpgProgram>>(emptyMap())

    private val _pinRequest = MutableStateFlow<PinRequest?>(null)
    val pinRequest: StateFlow<PinRequest?> = _pinRequest.asStateFlow()

    private val categories = repository.categories()
    private val locked = repository.lockedCategoryIds()

    /** Ohne Auswahl: Favoriten, falls vorhanden – sonst die erste nicht gesperrte Kategorie. */
    private val selection = combine(selected, categories, repository.favorites(), locked) { sel, cats, favorites, lockedIds ->
        sel ?: if (favorites.isNotEmpty()) FAVORITES_CATEGORY_ID else cats.firstOrNull { it.id !in lockedIds }?.id ?: FAVORITES_CATEGORY_ID
    }

    private val channels = combine(selection, locked, parentalSession.unlocked) { sel, lockedIds, unlocked ->
        Triple(sel, lockedIds, unlocked)
    }.flatMapLatest { (sel, lockedIds, unlocked) ->
        if (sel == FAVORITES_CATEGORY_ID) {
            repository.favorites().map { list -> if (unlocked) list else list.filter { it.categoryId !in lockedIds } }
        } else if (sel in lockedIds && !unlocked) {
            flow { emit(emptyList()) }
        } else {
            repository.channels(sel)
        }
    }

    val uiState: StateFlow<LiveTvUiState> = combine(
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
            nowPlaying = playing,
            nowMs = clock.nowMs(),
            isPinSet = meta.pinSet,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiveTvUiState())

    init {
        // "Jetzt läuft" für die sichtbare Senderliste minütlich aktualisieren.
        viewModelScope.launch {
            channels.collect { list -> refreshNowPlaying(list) }
        }
        viewModelScope.launch {
            while (true) {
                delay(60_000)
                refreshNowPlaying(uiState.value.channels)
            }
        }
    }

    private suspend fun refreshNowPlaying(list: List<Channel>) {
        nowPlaying.value = repository.nowPlaying(list.mapNotNull { it.epgChannelId }, clock.nowMs())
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

    private data class Quint(val categories: List<Category>, val selected: Long, val locked: Set<Long>, val unlocked: Boolean, val pinSet: Boolean)
}
