package com.c0replayer.core.database.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Liefert die aktive Quelle (null = alle Quellen). Implementierung in :core:data, gebunden per Hilt. */
interface ActiveSourceIdSource {
    val activeSourceId: Flow<Long?>

    /** Letzter bekannter Wert (Momentaufnahme für Paging-Fabriken); null = alle. */
    val currentSourceId: Long?

    /** Standard: keine Einschränkung. */
    object All : ActiveSourceIdSource {
        override val activeSourceId: Flow<Long?> = flowOf(null)
        override val currentSourceId: Long? = null
    }
}
