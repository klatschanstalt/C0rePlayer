package com.c0replayer.core.database.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.c0replayer.core.database.entity.EpisodeEntity
import com.c0replayer.core.database.entity.StreamHeaders
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.model.ContentKind
import kotlinx.coroutines.flow.Flow

@Dao
interface VodDao {
    /** Pro-Eintrag-Header (User-Agent/Referrer aus der M3U-Playlist) des Kanals mit dieser Stream-URL. */
    @Query("SELECT userAgent, referrer FROM channels WHERE sourceId = :sourceId AND streamUrl = :url LIMIT 1")
    suspend fun channelHeadersByUrl(sourceId: Long, url: String): StreamHeaders?

    /** Pro-Eintrag-Header des VOD-Eintrags (Film/Serie) mit dieser Stream-URL. */
    @Query("SELECT userAgent, referrer FROM vod_items WHERE sourceId = :sourceId AND streamUrl = :url LIMIT 1")
    suspend fun vodHeadersByUrl(sourceId: Long, url: String): StreamHeaders?

    @Upsert
    suspend fun upsertAll(items: List<VodItemEntity>)

    @Query("SELECT * FROM vod_items WHERE kind = :kind ORDER BY addedAt DESC LIMIT :limit")
    fun observeRecentlyAdded(kind: ContentKind, limit: Int = 30): Flow<List<VodItemEntity>>

    @Query(
        "SELECT * FROM vod_items WHERE kind = :kind AND (:sourceId IS NULL OR sourceId = :sourceId) " +
            "ORDER BY addedAt DESC LIMIT :limit",
    )
    fun observeRecentlyAddedFor(kind: ContentKind, sourceId: Long?, limit: Int = 30): Flow<List<VodItemEntity>>

    @Query(
        "SELECT * FROM vod_items WHERE kind = :kind AND (:sourceId IS NULL OR sourceId = :sourceId) " +
            "ORDER BY addedAt DESC, id DESC",
    )
    fun pagingRecentlyAddedFor(kind: ContentKind, sourceId: Long?): PagingSource<Int, VodItemEntity>

    @Query(
        "SELECT * FROM vod_items WHERE kind = :kind AND (:sourceId IS NULL OR sourceId = :sourceId) " +
            "AND (categoryId IS NULL OR categoryId NOT IN (:excludedCategoryIds)) ORDER BY addedAt DESC, id DESC",
    )
    fun pagingRecentlyAddedExcludingFor(kind: ContentKind, sourceId: Long?, excludedCategoryIds: List<Long>): PagingSource<Int, VodItemEntity>

    @Query("SELECT * FROM vod_items WHERE categoryId = :categoryId ORDER BY title COLLATE NOCASE")
    fun observeByCategory(categoryId: Long): Flow<List<VodItemEntity>>

    @Query("SELECT * FROM vod_items WHERE kind = :kind ORDER BY title COLLATE NOCASE LIMIT :limit OFFSET :offset")
    suspend fun getPage(kind: ContentKind, limit: Int, offset: Int): List<VodItemEntity>

    /** Paging: alle Titel einer Art, neueste zuerst (Index kind+addedAt); `id` macht die Reihenfolge stabil. */
    @Query("SELECT * FROM vod_items WHERE kind = :kind ORDER BY addedAt DESC, id DESC")
    fun pagingRecentlyAdded(kind: ContentKind): PagingSource<Int, VodItemEntity>

    /** Wie [pagingRecentlyAdded], aber ohne Titel aus [excludedCategoryIds] (gesperrt/ausgeblendet). */
    @Query(
        "SELECT * FROM vod_items WHERE kind = :kind AND (categoryId IS NULL OR categoryId NOT IN (:excludedCategoryIds)) " +
            "ORDER BY addedAt DESC, id DESC",
    )
    fun pagingRecentlyAddedExcluding(kind: ContentKind, excludedCategoryIds: List<Long>): PagingSource<Int, VodItemEntity>

    /** Paging: Titel einer Kategorie alphabetisch (Index categoryId+title). */
    @Query("SELECT * FROM vod_items WHERE categoryId = :categoryId ORDER BY title COLLATE NOCASE, id")
    fun pagingByCategory(categoryId: Long): PagingSource<Int, VodItemEntity>

    @Query("SELECT * FROM vod_items WHERE id = :id")
    suspend fun getById(id: Long): VodItemEntity?

    @Query("SELECT * FROM vod_items WHERE id = :id")
    fun observeById(id: Long): Flow<VodItemEntity?>

    @Query("SELECT COUNT(*) FROM vod_items WHERE sourceId = :sourceId")
    suspend fun countBySource(sourceId: Long): Int

    @Query("SELECT COUNT(*) FROM vod_items WHERE sourceId = :sourceId AND kind = :kind")
    suspend fun countBySourceAndKind(sourceId: Long, kind: ContentKind): Int

    @Query("DELETE FROM vod_items WHERE sourceId = :sourceId AND kind = :kind AND syncToken != :syncToken")
    suspend fun deleteStale(sourceId: Long, kind: ContentKind, syncToken: Long): Int

    @Upsert
    suspend fun upsertEpisodes(items: List<EpisodeEntity>)

    @Query("SELECT * FROM episodes WHERE seriesId = :seriesId ORDER BY season, episode")
    fun observeEpisodes(seriesId: Long): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE id = :id")
    suspend fun getEpisode(id: Long): EpisodeEntity?
}
