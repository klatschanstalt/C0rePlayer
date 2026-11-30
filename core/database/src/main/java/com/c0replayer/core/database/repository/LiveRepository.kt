package com.c0replayer.core.database.repository

import com.c0replayer.core.database.dao.CategoryDao
import com.c0replayer.core.database.dao.ChannelDao
import com.c0replayer.core.database.dao.EpgDao
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ChannelProgram
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.EpgProgram
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class LiveRepository @Inject constructor(
    private val categoryDao: CategoryDao,
    private val channelDao: ChannelDao,
    private val epgDao: EpgDao,
) {
    fun categories(kind: ContentKind = ContentKind.LIVE, includeHidden: Boolean = false): Flow<List<Category>> =
        categoryDao.observeByKind(kind, includeHidden).map { list -> list.map { it.asModel() } }

    fun lockedCategoryIds(): Flow<Set<Long>> = categoryDao.observeLockedIds().map { it.toSet() }

    fun channels(categoryId: Long): Flow<List<Channel>> =
        channelDao.observeByCategory(categoryId).map { list -> list.map { it.asModel() } }

    fun visibleChannels(): Flow<List<Channel>> = channelDao.observeVisible().map { list -> list.map { it.asModel() } }

    fun favorites(): Flow<List<Channel>> = channelDao.observeFavorites().map { list -> list.map { it.asModel() } }

    fun channel(id: Long): Flow<Channel?> = channelDao.observeById(id).map { it?.asModel() }

    suspend fun getChannel(id: Long): Channel? = channelDao.getById(id)?.asModel()

    /** Sender zu einer EPG-Kanal-ID (z. B. für Suchtreffer in EPG-Sendungen). */
    suspend fun channelForEpgId(epgChannelId: String): Channel? =
        channelDao.getByEpgIds(listOf(epgChannelId)).minByOrNull { it.sortOrder }?.asModel()

    /**
     * Ausweich-Sender für den Stream-Failover: gleiche (nicht leere) EPG-ID, anderer Eintrag, andere URL.
     * Sender anderer Quellen kommen zuerst – fällt ein Anbieter aus, hilft meist nur ein anderer.
     */
    suspend fun alternativesFor(channel: Channel, limit: Int = MAX_ALTERNATIVES): List<Channel> {
        val epgId = channel.epgChannelId?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        return channelDao.alternativesFor(epgId, channel.id, channel.sourceId, limit * 2)
            .map { it.asModel() }
            .filter { it.streamUrl.isNotBlank() && it.streamUrl != channel.streamUrl }
            .distinctBy { it.streamUrl }
            .take(limit)
    }

    suspend fun toggleFavorite(channelId: Long): Boolean = channelDao.toggleFavorite(channelId)

    suspend fun setChannelHidden(channelId: Long, hidden: Boolean) = channelDao.setHidden(channelId, hidden)

    // --- Kategorien-Editor ---
    suspend fun renameCategory(id: Long, name: String?) = categoryDao.rename(id, name?.trim()?.ifEmpty { null })
    suspend fun setCategoryHidden(id: Long, hidden: Boolean) = categoryDao.setHidden(id, hidden)
    suspend fun setCategoryLocked(id: Long, locked: Boolean) = categoryDao.setLocked(id, locked)
    suspend fun reorderCategories(orderedIds: List<Long>) = categoryDao.applyOrder(orderedIds)

    // --- EPG ---
    suspend fun programsInWindow(epgChannelIds: List<String>, startMs: Long, endMs: Long): Map<String, List<EpgProgram>> {
        if (epgChannelIds.isEmpty()) return emptyMap()
        // SQLite begrenzt die Anzahl gebundener Parameter; daher in Blöcken abfragen.
        return epgChannelIds.distinct().chunked(MAX_SQL_ARGS)
            .flatMap { chunk -> epgDao.getInWindow(chunk, startMs, endMs) }
            .map { it.asModel() }
            .groupBy { it.epgChannelId }
    }

    suspend fun nowPlaying(epgChannelIds: List<String>, nowMs: Long): Map<String, EpgProgram> {
        if (epgChannelIds.isEmpty()) return emptyMap()
        return epgChannelIds.distinct().chunked(MAX_SQL_ARGS)
            .flatMap { epgDao.getNowPlaying(it, nowMs) }
            .associate { it.epgChannelId to it.asModel() }
    }

    fun upcoming(epgChannelId: String, fromMs: Long, limit: Int = 20): Flow<List<EpgProgram>> =
        epgDao.observeUpcomingForChannel(epgChannelId, fromMs, limit).map { list -> list.map { it.asModel() } }

    suspend fun pastPrograms(epgChannelId: String, fromMs: Long, toMs: Long): List<EpgProgram> =
        epgDao.getForChannelBetween(epgChannelId, fromMs, toMs).map { it.asModel() }

    suspend fun program(id: Long): EpgProgram? = epgDao.getById(id)?.asModel()

    fun sportEvents(nowMs: Long, horizonMs: Long, limit: Int = 30): Flow<List<ChannelProgram>> =
        epgDao.observeSportEvents(nowMs, nowMs + horizonMs, limit).map { rows ->
            rows.map { ChannelProgram(it.channel.asModel(), it.program.asModel()) }
        }

    companion object {
        private const val MAX_SQL_ARGS = 900

        /** Höchstzahl an Ausweich-Streams je Sender. */
        const val MAX_ALTERNATIVES = 5
    }
}
