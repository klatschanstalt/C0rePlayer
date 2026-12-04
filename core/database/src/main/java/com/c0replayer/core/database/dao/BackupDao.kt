package com.c0replayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.c0replayer.core.database.entity.CategoryEntity
import com.c0replayer.core.database.entity.ChannelEntity
import com.c0replayer.core.database.entity.FavoriteEntity
import com.c0replayer.core.database.entity.ProfileEntity
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.database.entity.WatchProgressEntity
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

    /** Nur ausgeblendete Sender (Favoriten: [allFavorites]). */
    @Query("SELECT * FROM channels WHERE isHidden = 1")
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

    /** Fortschritt haengt an Room-IDs der ersetzten Inhalte (veraltet nach dem Ersetzen); das Backup liefert ihn neu. */
    @Query("DELETE FROM watch_progress")
    suspend fun deleteAllProgress()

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
        deleteAllProgress()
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
        "UPDATE channels SET isHidden = :hidden " +
            "WHERE sourceId = :sourceId AND remoteId = :remoteId",
    )
    suspend fun applyChannelFlags(sourceId: Long, remoteId: String, hidden: Boolean): Int

    /** Favoriten aller Profile mit Quell-Schlüssel des Senders. */
    @Query(
        "SELECT f.profileId AS profileId, c.sourceId AS sourceId, c.remoteId AS remoteId, f.sortOrder AS sortOrder " +
            "FROM favorites f INNER JOIN channels c ON c.id = f.channelId ORDER BY f.profileId, f.sortOrder",
    )
    suspend fun allFavorites(): List<FavoriteRow>

    @Query("SELECT id FROM channels WHERE sourceId = :sourceId AND remoteId = :remoteId LIMIT 1")
    suspend fun channelId(sourceId: Long, remoteId: String): Long?

    @Query("SELECT COUNT(*) FROM profiles WHERE id = :profileId")
    suspend fun profileCount(profileId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoriteEntity)

    @Query("SELECT * FROM watch_progress ORDER BY profileId, updatedAt DESC")
    suspend fun allProgress(): List<WatchProgressEntity>

    @Query("SELECT sourceId AS sourceId, remoteId AS remoteId, NULL AS seriesRemoteId FROM channels WHERE id = :id")
    suspend fun channelRef(id: Long): ProgressRef?

    @Query("SELECT sourceId AS sourceId, remoteId AS remoteId, NULL AS seriesRemoteId FROM vod_items WHERE id = :id")
    suspend fun vodRef(id: Long): ProgressRef?

    @Query(
        "SELECT e.sourceId AS sourceId, e.remoteId AS remoteId, v.remoteId AS seriesRemoteId " +
            "FROM episodes e INNER JOIN vod_items v ON v.id = e.seriesId WHERE e.id = :id",
    )
    suspend fun episodeRef(id: Long): ProgressRef?

    @Query("SELECT id FROM vod_items WHERE sourceId = :sourceId AND kind = :kind AND remoteId = :remoteId LIMIT 1")
    suspend fun vodId(sourceId: Long, kind: ContentKind, remoteId: String): Long?

    @Query(
        "SELECT e.id FROM episodes e INNER JOIN vod_items v ON v.id = e.seriesId " +
            "WHERE e.sourceId = :sourceId AND e.remoteId = :remoteId AND v.remoteId = :seriesRemoteId LIMIT 1",
    )
    suspend fun episodeId(sourceId: Long, remoteId: String, seriesRemoteId: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgress(progress: WatchProgressEntity)
}

/** Portabler Schluessel eines Inhalts (Quelle + Remote-ID); [seriesRemoteId] nur bei Episoden. */
data class ProgressRef(val sourceId: Long, val remoteId: String, val seriesRemoteId: String?)

data class FavoriteRow(val profileId: Long, val sourceId: Long, val remoteId: String, val sortOrder: Int)
