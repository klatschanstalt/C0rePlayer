package com.c0replayer.feature.livetv.editor

import com.c0replayer.core.datastore.ParentalSession
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.core.data.profile.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryEditorState(
    val kind: ContentKind = ContentKind.LIVE,
    val categories: List<Category> = emptyList(),
    val unlocked: Boolean = false,
    val isPinSet: Boolean = false,
)

/** Kategorien umbenennen, sortieren, ausblenden und per PIN sperren. Änderungen an Sperren erfordern den PIN. */
@HiltViewModel
class CategoryEditorViewModel @Inject constructor(
    private val repository: LiveRepository,
    private val parentalSession: ParentalSession,
    profileRepository: ProfileRepository,
) : ViewModel() {

    private val kind = MutableStateFlow(ContentKind.LIVE)

    val state: StateFlow<CategoryEditorState> = combine(
        kind,
        repositoryCategories(),
        parentalSession.unlocked,
        parentalSession.isPinSet,
        profileRepository.activeProfile,
    ) { k, cats, unlocked, pinSet, profile ->
        // Kinderprofil: gesperrte Kategorien nicht anzeigen (und damit nicht bearbeitbar).
        CategoryEditorState(k, ProfileFilter.visibleCategories(cats.filter { it.kind == k }, profile), unlocked, pinSet)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryEditorState())

    private fun repositoryCategories() = combine(
        repository.categories(ContentKind.LIVE, includeHidden = true),
        repository.categories(ContentKind.MOVIE, includeHidden = true),
        repository.categories(ContentKind.SERIES, includeHidden = true),
    ) { live, movies, series -> live + movies + series }

    private val _pinPrompt = MutableStateFlow<PinCheck?>(null)
    private val _pinVisible = MutableStateFlow(false)
    val pinVisible: StateFlow<Boolean> = _pinVisible.asStateFlow()
    val pinResult: StateFlow<PinCheck?> = _pinPrompt.asStateFlow()
    private var pendingLock: Pair<Long, Boolean>? = null

    fun setKind(value: ContentKind) {
        kind.value = value
    }

    fun rename(category: Category, name: String) {
        viewModelScope.launch { repository.renameCategory(category.id, name.takeIf { it != category.name }) }
    }

    fun setHidden(category: Category, hidden: Boolean) {
        viewModelScope.launch { repository.setCategoryHidden(category.id, hidden) }
    }

    /** Sperren/Entsperren nur mit gesetztem PIN und entsperrtem Tresor (sonst PIN-Abfrage). */
    fun setLocked(category: Category, locked: Boolean) {
        viewModelScope.launch {
            if (!parentalSession.isPinSet.first()) return@launch
            if (!parentalSession.unlocked.value) {
                pendingLock = category.id to locked
                _pinPrompt.value = null
                _pinVisible.value = true
                return@launch
            }
            repository.setCategoryLocked(category.id, locked)
        }
    }

    fun submitPin(pin: String) {
        viewModelScope.launch {
            val result = parentalSession.unlock(pin)
            if (result == PinCheck.Success) {
                _pinVisible.value = false
                pendingLock?.let { (id, locked) -> repository.setCategoryLocked(id, locked) }
                pendingLock = null
            } else {
                _pinPrompt.value = result
            }
        }
    }

    fun dismissPin() {
        _pinVisible.value = false
        pendingLock = null
    }

    /** Schrittweises Verschieben (Hoch/Runter-Tasten, D-Pad, Screenreader-Aktionen). */
    fun move(category: Category, delta: Int) {
        val list = state.value.categories
        val index = list.indexOfFirst { it.id == category.id }
        if (index < 0) return
        val moved = list.moved(index, index + delta)
        if (moved !== list) reorder(moved.map { it.id })
    }

    /** Übernimmt eine komplette neue Reihenfolge (Ende eines Drag & Drop). */
    fun reorder(orderedIds: List<Long>) {
        if (orderedIds == state.value.categories.map { it.id }) return
        viewModelScope.launch { repository.reorderCategories(orderedIds) }
    }
}
