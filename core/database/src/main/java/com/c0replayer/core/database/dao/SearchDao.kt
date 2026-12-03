package com.c0replayer.core.database.dao

import androidx.room.Dao
import androidx.room.RawQuery
import androidx.room.RoomRawQuery
import androidx.sqlite.SQLiteStatement
import com.c0replayer.core.database.entity.ChannelEntity
import com.c0replayer.core.database.entity.EpgProgramEntity
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.database.fts.FtsSchema
import com.c0replayer.core.model.ContentKind

/**
 * FTS-Abfragen. Die virtuellen Tabellen sind Room unbekannt (siehe [FtsSchema]) und werden daher
 * über [RawQuery] abgefragt. Der MATCH-Ausdruck wird immer als gebundener Parameter übergeben.
 * [RoomRawQuery] statt SupportSQLiteQuery, damit die DAO auch auf dem Desktop (Room/JVM) kompiliert.
 */
@Dao
abstract class SearchDao {
    @RawQuery(observedEntities = [ChannelEntity::class])
    protected abstract suspend fun rawChannels(query: RoomRawQuery): List<ChannelEntity>

    @RawQuery(observedEntities = [EpgProgramEntity::class])
    protected abstract suspend fun rawPrograms(query: RoomRawQuery): List<EpgProgramEntity>

    @RawQuery(observedEntities = [VodItemEntity::class])
    protected abstract suspend fun rawVod(query: RoomRawQuery): List<VodItemEntity>

    suspend fun searchChannels(match: String, limit: Int = 50, sourceId: Long? = null): List<ChannelEntity> = rawChannels(
        rawQuery(
            """
            SELECT c.* FROM channels c
            JOIN ${FtsSchema.CHANNELS.name} f ON f.rowid = c.id
            WHERE ${FtsSchema.CHANNELS.name} MATCH ? AND c.isHidden = 0 AND (? IS NULL OR c.sourceId = ?)
            ORDER BY length(c.name), c.name
            LIMIT ?
            """.trimIndent(),
            arrayOf<Any?>(match, sourceId, sourceId, limit),
        ),
    )

    /** Sucht Sendungen, die noch laufen oder in der Zukunft liegen (bzw. ab [fromMs]). */
    suspend fun searchPrograms(match: String, fromMs: Long, limit: Int = 50, sourceId: Long? = null): List<EpgProgramEntity> = rawPrograms(
        rawQuery(
            """
            SELECT p.* FROM epg_programs p
            JOIN ${FtsSchema.PROGRAMS.name} f ON f.rowid = p.id
            WHERE ${FtsSchema.PROGRAMS.name} MATCH ? AND p.endMs > ?
            AND (? IS NULL OR p.epgChannelId IN (SELECT epgChannelId FROM channels WHERE sourceId = ?))
            ORDER BY p.startMs
            LIMIT ?
            """.trimIndent(),
            arrayOf<Any?>(match, fromMs, sourceId, sourceId, limit),
        ),
    )

    suspend fun searchVod(match: String, kind: ContentKind, limit: Int = 50, sourceId: Long? = null): List<VodItemEntity> = rawVod(
        rawQuery(
            """
            SELECT v.* FROM vod_items v
            JOIN ${FtsSchema.VOD.name} f ON f.rowid = v.id
            WHERE ${FtsSchema.VOD.name} MATCH ? AND v.kind = ? AND (? IS NULL OR v.sourceId = ?)
            ORDER BY length(v.title), v.title
            LIMIT ?
            """.trimIndent(),
            arrayOf<Any?>(match, kind.name, sourceId, sourceId, limit),
        ),
    )

    private fun rawQuery(sql: String, args: Array<Any?>) = RoomRawQuery(sql) { statement -> statement.bindAll(args) }
}

/** Bindet Argumente positionsweise (1-basiert) wie SimpleSQLiteQuery. */
internal fun SQLiteStatement.bindAll(args: Array<Any?>) {
    args.forEachIndexed { index, value ->
        val position = index + 1
        when (value) {
            null -> bindNull(position)
            is String -> bindText(position, value)
            is Long -> bindLong(position, value)
            is Int -> bindLong(position, value.toLong())
            is Boolean -> bindBoolean(position, value)
            is Double -> bindDouble(position, value)
            is Float -> bindDouble(position, value.toDouble())
            is ByteArray -> bindBlob(position, value)
            else -> throw IllegalArgumentException("Unsupported bind type ${value::class.simpleName}")
        }
    }
}
