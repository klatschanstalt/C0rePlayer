package com.c0replayer.core.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Upsert
import com.c0replayer.core.database.entity.ChannelEntity
import com.c0replayer.core.database.entity.EpgProgramEntity
import kotlinx.coroutines.flow.Flow

data class ChannelProgramRow(
    @Embedded(prefix = "ch_") val channel: ChannelEntity,
    @Embedded val program: EpgProgramEntity,
)

@Dao
interface EpgDao {
    @Upsert
    suspend fun upsertAll(items: List<EpgProgramEntity>)

    /**
     * Sendungen der sichtbaren Sender im aktuellen Zeitfenster des EPG-Rasters (Viewport-Culling:
     * nur Zeilen und Zeitspannen, die tatsächlich gerendert werden, werden geladen).
     */
    @Query(
        """
        SELECT * FROM epg_programs
        WHERE epgChannelId IN (:epgChannelIds) AND endMs > :windowStart AND startMs < :windowEnd
        ORDER BY epgChannelId, startMs
        """,
    )
    suspend fun getInWindow(epgChannelIds: List<String>, windowStart: Long, windowEnd: Long): List<EpgProgramEntity>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE epgChannelId IN (:epgChannelIds) AND startMs <= :now AND endMs > :now
        """,
    )
    suspend fun getNowPlaying(epgChannelIds: List<String>, now: Long): List<EpgProgramEntity>

    @Query("SELECT * FROM epg_programs WHERE epgChannelId = :epgChannelId AND endMs > :from ORDER BY startMs LIMIT :limit")
    fun observeUpcomingForChannel(epgChannelId: String, from: Long, limit: Int = 20): Flow<List<EpgProgramEntity>>

    @Query("SELECT * FROM epg_programs WHERE epgChannelId = :epgChannelId AND startMs >= :from AND endMs <= :to ORDER BY startMs")
    suspend fun getForChannelBetween(epgChannelId: String, from: Long, to: Long): List<EpgProgramEntity>

    @Query("SELECT * FROM epg_programs WHERE id = :id")
    suspend fun getById(id: Long): EpgProgramEntity?

    /** Live- und kommende Sport-Events inkl. Sender für das Event-Carousel auf dem Startbildschirm. */
    @Query(
        """
        SELECT
            c.id AS ch_id, c.sourceId AS ch_sourceId, c.categoryId AS ch_categoryId, c.remoteId AS ch_remoteId,
            c.name AS ch_name, c.number AS ch_number, c.logoUrl AS ch_logoUrl, c.streamUrl AS ch_streamUrl,
            c.epgChannelId AS ch_epgChannelId, c.groupTitle AS ch_groupTitle, c.catchupType AS ch_catchupType,
            c.catchupDays AS ch_catchupDays, c.catchupSource AS ch_catchupSource, c.sortOrder AS ch_sortOrder,
            c.syncToken AS ch_syncToken, c.isFavorite AS ch_isFavorite, c.favoriteOrder AS ch_favoriteOrder,
            c.isHidden AS ch_isHidden,
            p.*
        FROM epg_programs p
        INNER JOIN channels c ON c.epgChannelId = p.epgChannelId
        WHERE p.isSportEvent = 1 AND p.endMs > :now AND p.startMs < :until AND c.isHidden = 0
        GROUP BY p.id
        ORDER BY p.startMs,
            EXISTS(SELECT 1 FROM favorites fav WHERE fav.channelId = c.id AND fav.profileId = :profileId) DESC, c.sortOrder
        LIMIT :limit
        """,
    )
    fun observeSportEvents(now: Long, until: Long, limit: Int = 30, profileId: Long = 1): Flow<List<ChannelProgramRow>>

    @Query("DELETE FROM epg_programs WHERE endMs < :before")
    suspend fun deleteEndedBefore(before: Long): Int

    @Query("DELETE FROM epg_programs WHERE sourceId = :sourceId AND syncToken != :syncToken")
    suspend fun deleteStale(sourceId: Long, syncToken: Long): Int

    @Query("SELECT COUNT(*) FROM epg_programs")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM epg_programs WHERE sourceId = :sourceId")
    suspend fun countBySource(sourceId: Long): Int
}
