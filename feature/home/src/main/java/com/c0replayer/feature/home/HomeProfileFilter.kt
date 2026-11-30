package com.c0replayer.feature.home

import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ChannelProgram
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress

/** Profil-Filter für Home-Carousels (reine Funktionen, JVM-testbar). */
object HomeProfileFilter {
    fun events(events: List<ChannelProgram>, hiddenCategoryIds: Set<Long>): List<ChannelProgram> =
        if (hiddenCategoryIds.isEmpty()) events else events.filter { it.channel.categoryId !in hiddenCategoryIds }

    fun channels(channels: List<Channel>, hiddenCategoryIds: Set<Long>): List<Channel> =
        if (hiddenCategoryIds.isEmpty()) channels else channels.filter { it.categoryId !in hiddenCategoryIds }

    fun vod(items: List<VodItem>, hiddenCategoryIds: Set<Long>): List<VodItem> =
        if (hiddenCategoryIds.isEmpty()) items else items.filter { it.categoryId !in hiddenCategoryIds }

    /** [categoryOf] liefert die Kategorie des Inhalts (null = unbekannt, bleibt sichtbar). */
    suspend fun progress(
        items: List<WatchProgress>,
        hiddenCategoryIds: Set<Long>,
        categoryOf: suspend (WatchProgress) -> Long?,
    ): List<WatchProgress> =
        if (hiddenCategoryIds.isEmpty()) items else items.filter { categoryOf(it) !in hiddenCategoryIds }
}
