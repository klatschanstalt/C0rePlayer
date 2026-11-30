package com.c0replayer.feature.vod

import com.c0replayer.core.model.OfflineDownload

/** Kinderprofil-Filter fuer die Download-Liste (reine Logik, JVM-testbar). */
object DownloadsProfileFilter {
    /** Zerlegt `"{typ}:{id}"` (siehe `WatchProgress.keyFor`) in Typ und ID; `null` bei ungueltigem Format. */
    fun parseKey(contentKey: String): Pair<String, Long>? {
        val i = contentKey.indexOf(':')
        if (i <= 0) return null
        val id = contentKey.substring(i + 1).toLongOrNull() ?: return null
        return contentKey.substring(0, i) to id
    }

    /** [categoryOf] liefert die Kategorie des Inhalts (null = unbekannt, bleibt sichtbar). */
    suspend fun apply(
        downloads: List<OfflineDownload>,
        hiddenCategoryIds: Set<Long>,
        categoryOf: suspend (type: String, id: Long) -> Long?,
    ): List<OfflineDownload> {
        if (hiddenCategoryIds.isEmpty()) return downloads
        return downloads.filter { d ->
            val (type, id) = parseKey(d.contentKey) ?: return@filter true
            categoryOf(type, id) !in hiddenCategoryIds
        }
    }
}
