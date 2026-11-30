package com.c0replayer.feature.vod

import com.c0replayer.core.database.repository.VodPageQuery
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.core.model.VodItem

/** Auswahl im VOD-Browser: die virtuelle Kategorie „Neu“ oder eine echte Kategorie. */
sealed interface VodSelection {
    data object New : VodSelection
    data class InCategory(val categoryId: Long) : VodSelection
}

object VodBrowserFilter {

    /**
     * Kategorien, deren Inhalte nicht über „Neu“ sichtbar werden dürfen: ausgeblendete und gesperrte.
     * [allCategories] muss ausgeblendete Kategorien enthalten.
     */
    fun restrictedCategoryIds(allCategories: List<Category>, lockedIds: Set<Long>): Set<Long> =
        allCategories.filter { it.isHidden }.mapTo(HashSet()) { it.id } + lockedIds

    /** Kinderprofil: gesperrte Kategorien zählen immer als eingeschränkt (unabhängig vom PIN-Tresor). */
    fun restrictedForProfile(restrictedIds: Set<Long>, allLockedIds: Set<Long>, profile: Profile?): Set<Long> =
        restrictedIds + ProfileFilter.hiddenCategoryIds(allLockedIds, profile)

    /** Entfernt Titel aus gesperrten bzw. ausgeblendeten Kategorien (relevant für die gemischte Liste „Neu“). */
    fun visibleItems(items: List<VodItem>, restrictedIds: Set<Long>): List<VodItem> =
        if (restrictedIds.isEmpty()) items else items.filter { it.categoryId == null || it.categoryId !in restrictedIds }

    /** Nach erfolgreicher PIN-Eingabe (PIN-Tresor entsperrt) gilt keine Kategorie mehr als gesperrt. */
    fun effectiveLocked(lockedIds: Set<Long>, unlocked: Boolean): Set<Long> = if (unlocked) emptySet() else lockedIds

    /** Ist die aktuelle Auswahl eine gesperrte Kategorie, wird kein Inhalt angezeigt. */
    fun isLocked(selection: VodSelection, lockedIds: Set<Long>): Boolean =
        selection is VodSelection.InCategory && selection.categoryId in lockedIds

    /** Fällt auf „Neu“ zurück, wenn die gewählte Kategorie nicht mehr existiert (z. B. nach Ausblenden). */
    fun sanitize(selection: VodSelection, visibleCategories: List<Category>): VodSelection = when (selection) {
        VodSelection.New -> selection
        is VodSelection.InCategory ->
            if (visibleCategories.any { it.id == selection.categoryId }) selection else VodSelection.New
    }

    /**
     * Paging-Abfrage für das Raster: „Neu“ zeigt die neuesten Titel der Art ohne gesperrte/ausgeblendete
     * Kategorien ([restrictedIds]), eine Kategorie ihre Titel alphabetisch. `null` = gesperrte Auswahl, nichts laden.
     */
    fun pageQuery(kind: ContentKind, selection: VodSelection, restrictedIds: Set<Long>, lockedIds: Set<Long>): VodPageQuery? = when {
        isLocked(selection, lockedIds) -> null
        selection is VodSelection.InCategory -> VodPageQuery.InCategory(selection.categoryId)
        else -> VodPageQuery.RecentlyAdded(kind, restrictedIds)
    }
}
