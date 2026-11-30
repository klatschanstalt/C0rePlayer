package com.c0replayer.core.database.repository

import kotlinx.coroutines.flow.Flow

/** Liefert die ID des aktiven Profils (Implementierung in :core:data, gebunden per Hilt). */
interface ActiveProfileIdSource {
    val activeProfileId: Flow<Long>
}
