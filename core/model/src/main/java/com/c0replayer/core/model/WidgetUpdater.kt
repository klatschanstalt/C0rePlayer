package com.c0replayer.core.model

/**
 * Meldet Datenänderungen, die das Favoriten-Widget betreffen (Favoriten, Kategoriesperren, Profil, Sync).
 * Die Datenschicht ruft dies unabhängig von Activity/UI auf; die Implementierung liegt in `:app-mobile`.
 */
interface WidgetUpdater {
    /** Nicht blockierend und entprellt: stößt das Neuzeichnen an (Aufruf aus beliebigem Thread). */
    fun favoritesChanged()

    /** Sofortiges, suspendierendes Neuzeichnen (z. B. am Ende eines Hintergrund-Workers). */
    suspend fun refresh()

    /** Ohne Wirkung (Tests, Module ohne Widget). */
    data object None : WidgetUpdater {
        override fun favoritesChanged() = Unit
        override suspend fun refresh() = Unit
    }
}
