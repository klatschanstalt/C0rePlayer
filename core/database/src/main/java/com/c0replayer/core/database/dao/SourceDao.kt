package com.c0replayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.c0replayer.core.database.entity.SourceEntity
import kotlinx.coroutines.flow.Flow

/** Zeile für die Quellenübersicht (Namen, Typ, Inhaltszahlen). */
data class SourceSummaryRow(
    val id: Long,
    val name: String,
    val type: String,
    val lastSyncedAt: Long?,
    val channelCount: Int,
    val movieCount: Int,
    val seriesCount: Int,
)

@Dao
interface SourceDao {
    @Query(
        """
        SELECT s.id AS id, s.name AS name, s.type AS type, s.lastSyncedAt AS lastSyncedAt,
          (SELECT COUNT(*) FROM channels WHERE sourceId = s.id) AS channelCount,
          (SELECT COUNT(*) FROM vod_items WHERE sourceId = s.id AND kind = 'MOVIE') AS movieCount,
          (SELECT COUNT(*) FROM vod_items WHERE sourceId = s.id AND kind = 'SERIES') AS seriesCount
        FROM sources s ORDER BY s.sortOrder, s.name
        """,
    )
    fun observeSummaries(): Flow<List<SourceSummaryRow>>

    @Query("SELECT * FROM sources ORDER BY sortOrder, name")
    fun observeAll(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources ORDER BY sortOrder, name")
    suspend fun getAll(): List<SourceEntity>

    @Query("SELECT * FROM sources WHERE enabled = 1 ORDER BY sortOrder, name")
    suspend fun getEnabled(): List<SourceEntity>

    @Query("SELECT * FROM sources WHERE id = :id")
    suspend fun getById(id: Long): SourceEntity?

    @Insert
    suspend fun insert(source: SourceEntity): Long

    @Update
    suspend fun update(source: SourceEntity)

    @Query("UPDATE sources SET lastSyncedAt = :timestamp WHERE id = :id")
    suspend fun updateLastSynced(id: Long, timestamp: Long)

    @Query("DELETE FROM sources WHERE id = :id")
    suspend fun delete(id: Long)
}
