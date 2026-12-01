package com.c0replayer.core.data.source

import com.c0replayer.core.common.AppResult
import com.c0replayer.core.data.sync.SourceSessions
import com.c0replayer.core.database.dao.SourceDao
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.database.repository.ActiveSourceIdSource
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.network.xtream.XtreamAccount
import com.c0replayer.core.network.xtream.XtreamClient
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

/** Übersicht einer Quelle für den Playlist-Umschalter. Server-Infos nur bei Xtream und nach [ActiveSourceRepository.refreshServerInfo]. */
data class SourceSummary(
    val id: Long,
    val name: String,
    val type: String,
    val lastSyncMs: Long?,
    val channelCount: Int,
    val movieCount: Int,
    val seriesCount: Int,
    val serverStatus: String? = null,
    val activeConnections: Int? = null,
    val maxConnections: Int? = null,
    val expiresAtMs: Long? = null,
)

/**
 * Aktive Quelle/Playlist (null = alle Quellen, Standard). Wird persistiert; fällt automatisch auf
 * "alle" zurück, sobald die gewählte Quelle gelöscht wurde.
 */
@Singleton
class ActiveSourceRepository internal constructor(
    private val prefs: UserPreferencesRepository,
    private val sourceDao: SourceDao,
    private val accountFetcher: suspend (SourceConfig) -> XtreamAccount?,
) : ActiveSourceIdSource {

    @Inject
    constructor(
        prefs: UserPreferencesRepository,
        sourceDao: SourceDao,
        sessions: SourceSessions,
        xtream: XtreamClient,
    ) : this(
        prefs,
        sourceDao,
        { source ->
            if (source.type != com.c0replayer.core.model.SourceType.XTREAM) {
                null
            } else {
                sessions.xtream(source)?.let { (xtream.authenticate(it) as? AppResult.Success)?.data }
            }
        },
    )

    @Volatile
    private var cached: Long? = null
    private val serverInfo = MutableStateFlow<Map<Long, XtreamAccount>>(emptyMap())

    override val currentSourceId: Long? get() = cached

    override val activeSourceId: Flow<Long?> =
        combine(prefs.activeSourceId, sourceDao.observeSummaries().map { rows -> rows.map { it.id }.toSet() }) { pref, ids ->
            pref to ids
        }.map { (pref, ids) ->
            if (pref != null && pref !in ids) {
                prefs.setActiveSourceId(null)
                null
            } else {
                pref
            }
        }.distinctUntilChanged().onEach { cached = it }

    val sources: Flow<List<SourceSummary>> = combine(sourceDao.observeSummaries(), serverInfo) { rows, info ->
        rows.map { r ->
            val acc = info[r.id]
            SourceSummary(
                id = r.id, name = r.name, type = r.type, lastSyncMs = r.lastSyncedAt,
                channelCount = r.channelCount, movieCount = r.movieCount, seriesCount = r.seriesCount,
                serverStatus = acc?.userInfo?.status,
                activeConnections = acc?.userInfo?.activeConnections,
                maxConnections = acc?.userInfo?.maxConnections,
                expiresAtMs = acc?.userInfo?.expDate?.takeIf { it > 0 }?.let { it * 1000L },
            )
        }
    }

    suspend fun setActiveSource(id: Long?) {
        val value = id?.takeIf { it > 0L }
        cached = value
        prefs.setActiveSourceId(value)
    }

    /** Fragt Konto-Infos (Status, Verbindungen, Ablauf) einer Xtream-Quelle ab; nur im Speicher gehalten. */
    suspend fun refreshServerInfo(id: Long) {
        val source = sourceDao.getById(id)?.asModel() ?: return
        val account = accountFetcher(source) ?: return
        serverInfo.update { it + (id to account) }
    }
}
