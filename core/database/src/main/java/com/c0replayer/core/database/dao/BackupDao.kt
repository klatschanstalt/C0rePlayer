package com.c0replayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.c0replayer.core.database.entity.CategoryEntity
import com.c0replayer.core.database.entity.ChannelEntity
import com.c0replayer.core.database.entity.ProfileEntity
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.model.ContentKind

/** Lese-/Schreibzugriffe für das verschlüsselte Backup (Export und ersetzender Import). */
@Dao
interface BackupDao {
    @Query("SELECT * FROM sources ORDER BY sortOrder, name")
    suspend fun allSources(): List<SourceEntity>

    @Query("SELECT * FROM profiles ORDER BY id")
    suspend fun allProfiles(): List<ProfileEntity>

    /** Nur Kategorien mit Benutzer-Anpassung (Umbenennung, Reihenfolge, ausgeblendet, gesperrt). */
    @Query("SELECT * FROM categories WHERE customName IS NOT NULL OR customSortOrder IS NOT NULL OR isHidden = 1 OR isLocked = 1")
    suspend fun customizedCategories(): List<CategoryEntity>

    /** Nur Favoriten und ausgeblendete Sender. */
    @Query("SELECT * FROM channels WHERE isFavorite = 1 OR isHidden = 1")
    suspend fun flaggedChannels(): List<ChannelEntity>

    @Query("DELETE FROM sources")
    suspend fun deleteAllSources()

    @Query("DELETE FROM epg_programs")
    suspend fun deleteAllEpg()

    @Query("DELETE FROM profiles")
    suspend fun deleteAllProfiles()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfiles(profiles: List<ProfileEntity>)

    @Insert
    suspend fun insertSource(source: SourceEntity): Long

    @Query("UPDATE watch_progress SET profileId = 1 WHERE profileId NOT IN (SELECT id FROM profiles)")
    suspend fun reassignOrphanProgress()

    /**
     * Ersetzt Quellen (samt Inhalten per Kaskade) und Profile atomar. Liefert die neuen Quell-IDs in
     * der Reihenfolge von [sources]; Kategorien/Sender entstehen erst durch den folgenden Sync.
     */
    @Transaction
    suspend fun replaceAll(sources: List<SourceEntity>, profiles: List<ProfileEntity>): List<Long> {
        deleteAllSources()
        deleteAllEpg()
        deleteAllProfiles()
        insertProfiles(profiles)
        reassignOrphanProgress()
        return sources.map { insertSource(it.copy(id = 0)) }
    }

    @Query(
        "UPDATE categories SET customName = :customName, customSortOrder = :sortOrder, isHidden = :hidden, isLocked = :locked " +
            "WHERE sourceId = :sourceId AND kind = :kind AND remoteId = :remoteId",
    )
    suspend fun applyCategoryFlags(
        sourceId: Long,
        kind: ContentKind,
        remoteId: String,
        customName: String?,
        sortOrder: Int?,
        hidden: Boolean,
        locked: Boolean,
    ): Int

    @Query(
        "UPDATE channels SET isFavorite = :favorite, favoriteOrder = :order, isHidden = :hidden " +
            "WHERE sourceId = :sourceId AND remoteId = :remoteId",
    )
    suspend fun applyChannelFlags(sourceId: Long, remoteId: String, favorite: Boolean, order: Int, hidden: Boolean): Int
}
