package com.c0replayer.core.database.repository

import com.c0replayer.core.database.dao.VodDao
import com.c0replayer.core.database.dao.WatchProgressDao
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class VodRepository @Inject constructor(
    private val vodDao: VodDao,
    private val progressDao: WatchProgressDao,
) {
    fun recentlyAdded(kind: ContentKind, limit: Int = 30): Flow<List<VodItem>> =
        vodDao.observeRecentlyAdded(kind, limit).map { list -> list.map { it.asModel() } }

    fun byCategory(categoryId: Long): Flow<List<VodItem>> = vodDao.observeByCategory(categoryId).map { list -> list.map { it.asModel() } }

    fun item(id: Long): Flow<VodItem?> = vodDao.observeById(id).map { it?.asModel() }

    suspend fun getItem(id: Long): VodItem? = vodDao.getById(id)?.asModel()

    fun episodes(seriesId: Long): Flow<List<Episode>> = vodDao.observeEpisodes(seriesId).map { list -> list.map { it.asModel() } }

    suspend fun getEpisode(id: Long): Episode? = vodDao.getEpisode(id)?.asModel()

    fun continueWatching(limit: Int = 20): Flow<List<WatchProgress>> =
        progressDao.observeContinueWatching(limit).map { list -> list.map { it.asModel() } }

    fun progressFor(keys: List<String>): Flow<Map<String, WatchProgress>> =
        progressDao.observeByKeys(keys).map { list -> list.associate { it.contentKey to it.asModel() } }

    suspend fun removeProgress(key: String) = progressDao.delete(key)
}
