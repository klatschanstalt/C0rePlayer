package com.c0replayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.c0replayer.core.database.entity.DownloadEntity
import com.c0replayer.core.database.entity.ReminderEntity
import com.c0replayer.core.database.entity.WatchProgressEntity
import com.c0replayer.core.model.DownloadState
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchProgressDao {
    @Upsert
    suspend fun upsert(progress: WatchProgressEntity)

    @Query("SELECT * FROM watch_progress WHERE completed = 0 AND positionMs > 0 ORDER BY updatedAt DESC LIMIT :limit")
    fun observeContinueWatching(limit: Int = 20): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress WHERE contentKey = :key")
    suspend fun get(key: String): WatchProgressEntity?

    @Query("SELECT * FROM watch_progress WHERE contentKey IN (:keys)")
    fun observeByKeys(keys: List<String>): Flow<List<WatchProgressEntity>>

    @Query("DELETE FROM watch_progress WHERE contentKey = :key")
    suspend fun delete(key: String)
}

@Dao
interface ReminderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Query("SELECT * FROM reminders WHERE startMs >= :from ORDER BY startMs")
    fun observeUpcoming(from: Long): Flow<List<ReminderEntity>>

    @Query("SELECT programId FROM reminders")
    fun observeProgramIds(): Flow<List<Long>>

    @Query("SELECT * FROM reminders WHERE programId = :programId")
    suspend fun getByProgram(programId: Long): ReminderEntity?

    @Query("DELETE FROM reminders WHERE programId = :programId")
    suspend fun deleteByProgram(programId: Long)

    @Query("DELETE FROM reminders WHERE startMs < :before")
    suspend fun deleteOlderThan(before: Long)
}

@Dao
interface DownloadDao {
    @Upsert
    suspend fun upsert(download: DownloadEntity)

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun get(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE contentKey = :contentKey AND state = :state LIMIT 1")
    suspend fun findByContent(contentKey: String, state: DownloadState = DownloadState.COMPLETED): DownloadEntity?

    @Query("UPDATE downloads SET state = :state, bytesDownloaded = :bytes, totalBytes = :total WHERE id = :id")
    suspend fun updateProgress(id: String, state: DownloadState, bytes: Long, total: Long)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: String)
}
