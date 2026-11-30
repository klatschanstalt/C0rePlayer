package com.c0replayer.feature.livetv

import com.c0replayer.core.model.Channel

/** Profil-Filter für Senderlisten (reine Funktion, JVM-testbar). */
object LiveTvProfileFilter {
    /** Entfernt Sender aus [hiddenCategoryIds] (Kinderprofil: gesperrte Kategorien). */
    fun channels(channels: List<Channel>, hiddenCategoryIds: Set<Long>): List<Channel> =
        if (hiddenCategoryIds.isEmpty()) channels else channels.filter { it.categoryId !in hiddenCategoryIds }
}
