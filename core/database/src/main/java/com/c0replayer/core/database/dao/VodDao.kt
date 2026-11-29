package com.c0replayer.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.c0replayer.core.database.entity.EpisodeEntity
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.model.ContentKind
import kotlinx.coroutines.flow.Flow

@Dao
interface VodDao {
    @Upsert
    suspend fun upsertAll(items: List<VodItemEntity>)

    @Query("SELECT * FROM vod_items WHERE kind = :kind ORDER BY addedAt DESC LIMIT :limit")
    fun observeRecentlyAdded(kind: ContentKind, limit: Int = 30): Flow<List<VodItemEntity>>

    @Query("SELECT * FROM vod_items WHERE categoryId = :categoryId ORDER BY title COLLATE NOCASE")
    fun observeByCategory(categoryId: Long): Flow<List<VodItemEntity>>

    @Query("SELECT * FROM vod_items WHERE kind = :kind ORDER BY title COLLATE NOCASE LIMIT :limit OFFSET :offset")
    suspend fun getPage(kind: ContentKind, limit: Int, offset: Int): List<VodItemEntity>

    @Query("SELECT * FROM vod_items WHERE id = :id")
    suspend fun getById(id: Long): VodItemEntity?

    @Query("SELECT * FROM vod_items WHERE id = :id")
    fun observeById(id: Long): Flow<VodItemEntity?>

    @Query("DELETE FROM vod_items WHERE sourceId = :sourceId AND kind = :kind AND syncToken != :syncToken")
    suspend fun deleteStale(sourceId: Long, kind: ContentKind, syncToken: Long): Int

    @Upsert
    suspend fun upsertEpisodes(items: List<EpisodeEntity>)

    @Query("SELECT * FROM episodes WHERE seriesId = :seriesId ORDER BY season, episode")
    fun observeEpisodes(seriesId: Long): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE id = :id")
    suspend fun getEpisode(id: Long): EpisodeEntity?
}
