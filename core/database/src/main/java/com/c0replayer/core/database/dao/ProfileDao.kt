package com.c0replayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.c0replayer.core.database.entity.ProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY id")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY id")
    suspend fun getAll(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun getById(id: Long): ProfileEntity?

    @Insert
    suspend fun insert(profile: ProfileEntity): Long

    @Query("UPDATE profiles SET name = :name, isKids = :isKids WHERE id = :id")
    suspend fun update(id: Long, name: String, isKids: Boolean)

    /** Das Standardprofil (id 1) wird nie gelöscht. Liefert die Zahl gelöschter Zeilen. */
    @Query("DELETE FROM profiles WHERE id = :id AND id != 1")
    suspend fun delete(id: Long): Int

    /** Fortschritt eines gelöschten Profils fällt an das Standardprofil zurück. */
    @Query("UPDATE watch_progress SET profileId = 1 WHERE profileId = :id")
    suspend fun reassignProgressToDefault(id: Long)
}
