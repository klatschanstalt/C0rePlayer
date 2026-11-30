package com.c0replayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.c0replayer.core.database.entity.ChannelEntity
import com.c0replayer.core.database.entity.FavoriteEntity
import kotlinx.coroutines.flow.Flow

/** Favoriten pro Profil. */
@Dao
interface FavoriteDao {
    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN favorites f ON f.channelId = c.id
        WHERE f.profileId = :profileId
        ORDER BY f.sortOrder, c.name
        """,
    )
    fun observeChannels(profileId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT channelId FROM favorites WHERE profileId = :profileId")
    fun observeIds(profileId: Long): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM favorites WHERE profileId = :profileId AND channelId = :channelId")
    suspend fun count(profileId: Long, channelId: Long): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM favorites WHERE profileId = :profileId")
    suspend fun nextOrder(profileId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE profileId = :profileId AND channelId = :channelId")
    suspend fun delete(profileId: Long, channelId: Long)

    @Query("DELETE FROM favorites WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)

    /** Schaltet den Favoriten-Status um; `false`, wenn der Sender nicht existiert. Liefert den neuen Status. */
    @Transaction
    suspend fun toggle(profileId: Long, channelId: Long): Boolean {
        if (count(profileId, channelId) > 0) {
            delete(profileId, channelId)
            return false
        }
        insert(FavoriteEntity(profileId, channelId, nextOrder(profileId)))
        return true
    }
}
