package com.c0replayer.feature.vod

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState

/** Was der Inhaltsbereich des VOD-Browsers zeigt. Reine Ableitung, JVM-testbar. */
enum class VodGridStatus { LOADING, NO_CONTENT, LOCKED, ERROR, EMPTY, CONTENT }

object VodGridStatuses {
    /**
     * Leitet den Zustand aus Browser-Zustand und Paging-Ladezustand ab.
     * Reihenfolge: gesperrte Auswahl vor allem anderen (es wird bewusst nichts geladen),
     * vorhandene Titel bleiben sichtbar, auch wenn ein Nachladen läuft oder scheitert.
     */
    fun of(state: VodBrowserUiState, itemCount: Int, refresh: LoadState): VodGridStatus = when {
        state.isLoading -> VodGridStatus.LOADING
        state.selectionLocked -> VodGridStatus.LOCKED
        itemCount > 0 -> VodGridStatus.CONTENT
        refresh is LoadState.Loading -> VodGridStatus.LOADING
        refresh is LoadState.Error -> VodGridStatus.ERROR
        state.categories.isEmpty() && state.selection == VodSelection.New -> VodGridStatus.NO_CONTENT
        else -> VodGridStatus.EMPTY
    }
}

/** Adaptive Aufteilung: ab der Material-Breakpoint-Breite „Expanded“ stehen Liste und Detail nebeneinander. */
object VodLayout {
    /** Entspricht `WindowWidthSizeClass.EXPANDED` (840 dp), gemessen an der tatsächlich verfügbaren Breite. */
    val ExpandedMinWidth: Dp = 840.dp

    /** Anteil der Listenspalte im Zweispalten-Layout. */
    const val LIST_PANE_FRACTION = 0.55f

    fun isTwoPane(availableWidth: Dp): Boolean = availableWidth >= ExpandedMinWidth
}
