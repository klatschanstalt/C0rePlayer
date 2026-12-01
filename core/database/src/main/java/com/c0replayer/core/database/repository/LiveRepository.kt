package com.c0replayer.core.database.repository

import com.c0replayer.core.database.dao.CategoryDao
import com.c0replayer.core.database.dao.ChannelDao
import com.c0replayer.core.database.dao.EpgDao
import com.c0replayer.core.database.dao.FavoriteDao
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ChannelProgram
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.model.WidgetUpdater
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

@Singleton
class LiveRepository @Inject constructor(
    private val categoryDao: CategoryDao,
    private val channelDao: ChannelDao,
    private val epgDao: EpgDao,
    private val favoriteDao: FavoriteDao,
    private val activeProfile: ActiveProfileIdSource,
    private val activeSource: ActiveSourceIdSource = ActiveSourceIdSource.All,
    private val widgetUpdater: WidgetUpdater = WidgetUpdater.None,
) {
    private val profileId: Flow<Long> = activeProfile.activeProfileId.distinctUntilChanged()
    private val sourceFilter: Flow<Long?> = activeSource.activeSourceId.distinctUntilChanged()

    private fun Flow<List<Channel>>.inActiveSource(): Flow<List<Channel>> =
        combine(this, sourceFilter) { list, sid -> if (sid == null) list else list.filter { it.sourceId == sid } }

    /** IDs der Favoriten-Sender des aktiven Profils. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun favoriteIds(): Flow<Set<Long>> =
        profileId.flatMapLatest { favoriteDao.observeIds(it) }.map { it.toSet() }

    private fun Flow<List<com.c0replayer.core.database.entity.ChannelEntity>>.withFavorites(): Flow<List<Channel>> =
        combine(this, favoriteIds()) { list, ids -> list.map { it.asModel().copy(isFavorite = it.id in ids) } }

    fun categories(kind: ContentKind = ContentKind.LIVE, includeHidden: Boolean = false): Flow<List<Category>> =
        combine(categoryDao.observeByKind(kind, includeHidden), sourceFilter) { list, sid ->
            list.filter { sid == null || it.sourceId == sid }.map { it.asModel() }
        }

    fun lockedCategoryIds(): Flow<Set<Long>> = categoryDao.observeLockedIds().map { it.toSet() }

    fun channels(categoryId: Long): Flow<List<Channel>> = channelDao.observeByCategory(categoryId).withFavorites()

    fun visibleChannels(): Flow<List<Channel>> = channelDao.observeVisible().withFavorites().inActiveSource()

    /** Favoriten des aktiven Profils, in der gewählten Reihenfolge. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun favorites(): Flow<List<Channel>> =
        profileId.flatMapLatest { favoriteDao.observeChannels(it) }
            .map { list -> list.map { it.asModel().copy(isFavorite = true) } }
            .inActiveSource()

    fun channel(id: Long): Flow<Channel?> =
        combine(channelDao.observeById(id), favoriteIds()) { c, ids -> c?.asModel()?.copy(isFavorite = c.id in ids) }

    suspend fun getChannel(id: Long): Channel? =
        channelDao.getById(id)?.let { it.asModel().copy(isFavorite = favoriteIds().first().contains(it.id)) }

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

    /** Schaltet den Favoriten-Status des Senders für das aktive Profil um; liefert den neuen Status. */
    suspend fun toggleFavorite(channelId: Long): Boolean {
        if (channelDao.getById(channelId) == null) return false
        return favoriteDao.toggle(profileId.first(), channelId).also { widgetUpdater.favoritesChanged() }
    }

    suspend fun setChannelHidden(channelId: Long, hidden: Boolean) {
        channelDao.setHidden(channelId, hidden)
        widgetUpdater.favoritesChanged()
    }

    // --- Kategorien-Editor ---
    suspend fun renameCategory(id: Long, name: String?) = categoryDao.rename(id, name?.trim()?.ifEmpty { null })
    suspend fun setCategoryHidden(id: Long, hidden: Boolean) {
        categoryDao.setHidden(id, hidden)
        widgetUpdater.favoritesChanged()
    }
    suspend fun setCategoryLocked(id: Long, locked: Boolean) {
        categoryDao.setLocked(id, locked)
        widgetUpdater.favoritesChanged()
    }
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

    @OptIn(ExperimentalCoroutinesApi::class)
    fun sportEvents(nowMs: Long, horizonMs: Long, limit: Int = 30): Flow<List<ChannelProgram>> =
        profileId.flatMapLatest { pid ->
            combine(epgDao.observeSportEvents(nowMs, nowMs + horizonMs, limit, pid), favoriteDao.observeIds(pid), sourceFilter) { rows, ids, sid ->
                val fav = ids.toSet()
                rows.filter { sid == null || it.channel.sourceId == sid }.map { ChannelProgram(it.channel.asModel().copy(isFavorite = it.channel.id in fav), it.program.asModel()) }
            }
        }

    companion object {
        private const val MAX_SQL_ARGS = 900

        /** Höchstzahl an Ausweich-Streams je Sender. */
        const val MAX_ALTERNATIVES = 5
    }
}
