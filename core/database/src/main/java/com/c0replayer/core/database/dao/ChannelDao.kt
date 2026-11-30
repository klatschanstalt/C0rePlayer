package com.c0replayer.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.c0replayer.core.database.entity.ChannelEntity
import com.c0replayer.core.database.entity.ChannelImport
import kotlinx.coroutines.flow.Flow

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels WHERE categoryId = :categoryId AND isHidden = 0 ORDER BY sortOrder, name")
    fun observeByCategory(categoryId: Long): Flow<List<ChannelEntity>>

    /** Alle sichtbaren Sender außerhalb ausgeblendeter Kategorien (Basis für das EPG-Raster). */
    @Query(
        """
        SELECT c.* FROM channels c
        LEFT JOIN categories cat ON cat.id = c.categoryId
        WHERE c.isHidden = 0 AND (cat.id IS NULL OR cat.isHidden = 0)
        ORDER BY COALESCE(cat.customSortOrder, cat.remoteOrder, 0), c.sortOrder, c.name
        """,
    )
    fun observeVisible(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE isFavorite = 1 ORDER BY favoriteOrder, name")
    fun observeFavorites(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE id = :id")
    suspend fun getById(id: Long): ChannelEntity?

    @Query("SELECT * FROM channels WHERE id = :id")
    fun observeById(id: Long): Flow<ChannelEntity?>

    @Query("SELECT * FROM channels WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<ChannelEntity>

    @Query("SELECT * FROM channels WHERE epgChannelId IN (:epgIds)")
    suspend fun getByEpgIds(epgIds: List<String>): List<ChannelEntity>

    /** Andere Sender mit derselben EPG-ID (Stream-Failover); fremde Quellen zuerst, dann nach Sortierung. */
    @Query(
        """
        SELECT * FROM channels
        WHERE epgChannelId = :epgId AND id != :excludeId
        ORDER BY (sourceId = :preferOtherThanSourceId), sortOrder, name
        LIMIT :limit
        """,
    )
    suspend fun alternativesFor(epgId: String, excludeId: Long, preferOtherThanSourceId: Long, limit: Int): List<ChannelEntity>

    @Query("SELECT DISTINCT epgChannelId FROM channels WHERE sourceId = :sourceId AND epgChannelId IS NOT NULL")
    suspend fun epgIdsForSource(sourceId: Long): List<String>

    @Query("SELECT COUNT(*) FROM channels WHERE sourceId = :sourceId")
    suspend fun countBySource(sourceId: Long): Int

    @Upsert(entity = ChannelEntity::class)
    suspend fun upsertImports(items: List<ChannelImport>)

    @Query("SELECT COALESCE(MAX(favoriteOrder), -1) + 1 FROM channels WHERE isFavorite = 1")
    suspend fun nextFavoriteOrder(): Int

    @Query("UPDATE channels SET isFavorite = :favorite, favoriteOrder = :order WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean, order: Int)

    @Transaction
    suspend fun toggleFavorite(id: Long): Boolean {
        val current = getById(id) ?: return false
        val newValue = !current.isFavorite
        setFavorite(id, newValue, if (newValue) nextFavoriteOrder() else 0)
        return newValue
    }

    @Query("UPDATE channels SET isHidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: Long, hidden: Boolean)

    @Query("DELETE FROM channels WHERE sourceId = :sourceId AND syncToken != :syncToken")
    suspend fun deleteStale(sourceId: Long, syncToken: Long): Int
}
