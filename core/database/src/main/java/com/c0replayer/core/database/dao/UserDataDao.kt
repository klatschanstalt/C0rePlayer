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

    @Query(
        "SELECT * FROM watch_progress WHERE profileId = :profileId AND completed = 0 AND positionMs > 0 " +
            "ORDER BY updatedAt DESC LIMIT :limit",
    )
    fun observeContinueWatching(profileId: Long, limit: Int = 20): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress WHERE profileId = :profileId AND contentKey = :key")
    suspend fun get(profileId: Long, key: String): WatchProgressEntity?

    @Query("SELECT * FROM watch_progress WHERE profileId = :profileId AND contentKey IN (:keys)")
    fun observeByKeys(profileId: Long, keys: List<String>): Flow<List<WatchProgressEntity>>

    @Query("DELETE FROM watch_progress WHERE profileId = :profileId AND contentKey = :key")
    suspend fun delete(profileId: Long, key: String)

    @Query("DELETE FROM watch_progress WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)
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
