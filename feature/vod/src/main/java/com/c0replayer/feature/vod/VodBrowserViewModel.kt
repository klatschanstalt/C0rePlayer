package com.c0replayer.feature.vod

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.database.repository.VodRepository
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.VodItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

data class VodBrowserUiState(
    val kind: ContentKind = ContentKind.MOVIE,
    val categories: List<Category> = emptyList(),
    val lockedCategoryIds: Set<Long> = emptySet(),
    val selection: VodSelection = VodSelection.New,
    val items: List<VodItem> = emptyList(),
    val isLoading: Boolean = true,
) {
    val selectionLocked: Boolean get() = VodBrowserFilter.isLocked(selection, lockedCategoryIds)

    /** Keine einzige Kategorie und keine Titel: Es wurde noch keine Quelle mit VOD-Inhalten eingerichtet. */
    val hasNoContent: Boolean get() = !isLoading && categories.isEmpty() && items.isEmpty()
}

private data class BrowserContent(
    val visible: List<Category>,
    val restrictedIds: Set<Long>,
    val lockedIds: Set<Long>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class VodBrowserViewModel @Inject constructor(
    private val vodRepository: VodRepository,
    private val liveRepository: LiveRepository,
) : ViewModel() {

    private val kind = MutableStateFlow(ContentKind.MOVIE)
    private val selections = MutableStateFlow<Map<ContentKind, VodSelection>>(emptyMap())

    private val content: Flow<BrowserContent> = kind.flatMapLatest { k ->
        combine(
            liveRepository.categories(k),
            liveRepository.categories(k, includeHidden = true),
            liveRepository.lockedCategoryIds(),
        ) { visible, all, locked ->
            BrowserContent(visible, VodBrowserFilter.restrictedCategoryIds(all, locked), locked)
        }
    }

    private val selection: Flow<VodSelection> = combine(kind, selections, content) { k, map, c ->
        VodBrowserFilter.sanitize(map[k] ?: VodSelection.New, c.visible)
    }.distinctUntilChanged()

    private val items: Flow<List<VodItem>?> = combine(kind, selection, content) { k, sel, c -> Triple(k, sel, c) }
        .flatMapLatest { (k, sel, c) ->
            when {
                VodBrowserFilter.isLocked(sel, c.lockedIds) -> flowOf(emptyList())
                sel is VodSelection.InCategory -> vodRepository.byCategory(sel.categoryId)
                else -> vodRepository.recentlyAdded(k, NEW_LIMIT).map { VodBrowserFilter.visibleItems(it, c.restrictedIds) }
            }.map<List<VodItem>, List<VodItem>?> { it }.onStart { emit(null) }
        }

    val uiState: StateFlow<VodBrowserUiState> = combine(kind, content, selection, items) { k, c, sel, list ->
        VodBrowserUiState(
            kind = k,
            categories = c.visible,
            lockedCategoryIds = c.lockedIds,
            selection = sel,
            items = list.orEmpty(),
            isLoading = list == null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VodBrowserUiState())

    fun selectKind(newKind: ContentKind) {
        kind.value = newKind
    }

    fun select(selection: VodSelection) {
        selections.value = selections.value + (kind.value to selection)
    }

    private companion object {
        const val NEW_LIMIT = 200
    }
}
