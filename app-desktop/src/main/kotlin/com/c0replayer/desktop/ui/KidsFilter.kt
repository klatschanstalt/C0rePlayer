package com.c0replayer.desktop.ui

import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.desktop.app.AppGraph
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** Kategorie-IDs, die im aktiven Profil unsichtbar sind (Kinderprofil: alle PIN-gesperrten Kategorien, sonst leer). */
fun AppGraph.hiddenCategoryIds(): Flow<Set<Long>> =
    combine(live.lockedCategoryIds(), profiles.activeProfile) { ids, profile ->
        ProfileFilter.hiddenCategoryIds(ids, profile)
    }.distinctUntilChanged()
