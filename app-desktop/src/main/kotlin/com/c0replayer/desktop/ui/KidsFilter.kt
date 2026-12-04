package com.c0replayer.desktop.ui

import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.desktop.app.AppGraph
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Kategorie-IDs, die aktuell unsichtbar sind: im Kinderprofil alle PIN-gesperrten Kategorien; zusätzlich bei aktivem
 * „Gesperrte Kategorien ausblenden“ alle gesperrten, solange die Sitzung nicht per PIN entsperrt wurde.
 */
fun AppGraph.hiddenCategoryIds(): Flow<Set<Long>> =
    combine(
        live.lockedCategoryIds(),
        profiles.activeProfile,
        preferences.preferences.map { it.hideLockedCategories }.distinctUntilChanged(),
        lockedCategoriesUnlocked,
    ) { ids, profile, hideLocked, unlocked ->
        ProfileFilter.hiddenCategoryIds(ids, profile, hideLocked, unlocked)
    }.distinctUntilChanged()
