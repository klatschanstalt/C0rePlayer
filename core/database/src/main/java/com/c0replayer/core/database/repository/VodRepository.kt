package com.c0replayer.core.database.repository

import androidx.paging.PagingSource
import com.c0replayer.core.database.dao.VodDao
import com.c0replayer.core.database.dao.WatchProgressDao
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Welche Titel ein VOD-Raster seitenweise lädt. */
sealed interface VodPageQuery {
    /** Neueste Titel einer Art; Titel aus [excludedCategoryIds] (gesperrt/ausgeblendet) fehlen. */
    data class RecentlyAdded(val kind: ContentKind, val excludedCategoryIds: Set<Long> = emptySet()) : VodPageQuery

    /** Alle Titel einer Kategorie, alphabetisch. */
    data class InCategory(val categoryId: Long) : VodPageQuery
}

@Singleton
class VodRepository @Inject constructor(
    private val vodDao: VodDao,
    private val progressDao: WatchProgressDao,
    private val activeSource: ActiveSourceIdSource = ActiveSourceIdSource.All,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun recentlyAdded(kind: ContentKind, limit: Int = 30): Flow<List<VodItem>> =
        activeSource.activeSourceId.distinctUntilChanged()
            .flatMapLatest { sid -> vodDao.observeRecentlyAddedFor(kind, sid, limit) }
            .map { list -> list.map { it.asModel() } }

    fun byCategory(categoryId: Long): Flow<List<VodItem>> = vodDao.observeByCategory(categoryId).map { list -> list.map { it.asModel() } }

    /**
     * Neue Room-[PagingSource] für [query]. Jede Invalidierung (z. B. Sync) braucht eine frische Instanz,
     * daher als Fabrik im `Pager` verwenden. Liefert Entities; das Mapping auf [VodItem] erfolgt auf PagingData-Ebene.
     */
    fun pagingSource(query: VodPageQuery): PagingSource<Int, VodItemEntity> = when (query) {
        is VodPageQuery.RecentlyAdded ->
            if (query.excludedCategoryIds.isEmpty()) {
                vodDao.pagingRecentlyAddedFor(query.kind, activeSource.currentSourceId)
            } else {
                vodDao.pagingRecentlyAddedExcludingFor(query.kind, activeSource.currentSourceId, query.excludedCategoryIds.toList())
            }
        is VodPageQuery.InCategory -> vodDao.pagingByCategory(query.categoryId)
    }

    fun item(id: Long): Flow<VodItem?> = vodDao.observeById(id).map { it?.asModel() }

    suspend fun getItem(id: Long): VodItem? = vodDao.getById(id)?.asModel()

    fun episodes(seriesId: Long): Flow<List<Episode>> = vodDao.observeEpisodes(seriesId).map { list -> list.map { it.asModel() } }

    suspend fun getEpisode(id: Long): Episode? = vodDao.getEpisode(id)?.asModel()

    fun continueWatching(profileId: Long, limit: Int = 20): Flow<List<WatchProgress>> =
        progressDao.observeContinueWatching(profileId, limit).map { list -> list.map { it.asModel() } }

    fun progressFor(profileId: Long, keys: List<String>): Flow<Map<String, WatchProgress>> =
        progressDao.observeByKeys(profileId, keys).map { list -> list.associate { it.contentKey to it.asModel() } }

    suspend fun removeProgress(profileId: Long, key: String) = progressDao.delete(profileId, key)
}
