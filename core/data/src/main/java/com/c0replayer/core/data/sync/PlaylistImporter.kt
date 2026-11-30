package com.c0replayer.core.data.sync

import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.entity.ChannelImport
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.database.entity.asEntity
import com.c0replayer.core.database.entity.asImport
import com.c0replayer.core.database.util.BatchWriter
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.parsers.m3u.M3uMapper
import com.c0replayer.core.parsers.m3u.M3uParseStats
import com.c0replayer.core.parsers.m3u.M3uParser
import java.io.InputStream
import javax.inject.Inject

data class PlaylistImportResult(
    val channels: Int,
    val movies: Int,
    val series: Int,
    val categories: Int,
    val epgUrls: List<String>,
    val skipped: Int = 0,
    val duplicates: Int = 0,
    val failed: Int = 0,
)

/** M3U-Import: Streaming-Parser → Batches à 1.000 → Room. Kategorien werden aus `group-title` abgeleitet. */
class PlaylistImporter @Inject constructor(
    private val database: C0reDatabase,
    private val parser: M3uParser,
) {
    suspend fun import(sourceId: Long, input: InputStream, syncToken: Long, nowMs: Long, onProgress: (Int) -> Unit = {}): PlaylistImportResult {
        val channelDao = database.channelDao()
        val vodDao = database.vodDao()
        val categoryDao = database.categoryDao()
        val channelWriter = BatchWriter<ChannelImport>(database) { channelDao.upsertImports(it) }
        val vodWriter = BatchWriter<VodItemEntity>(database) { vodDao.upsertAll(it) }

        // Pro Inhaltstyp: Gruppe → Reihenfolge des ersten Auftretens (klein, auch bei 100k Sendern nur ~Hunderte)
        val groups = HashMap<ContentKind, LinkedHashMap<String?, Int>>()
        var liveOrder = 0
        var movies = 0
        var series = 0

        val stats = M3uParseStats()
        val seen = HashSet<String>()
        var duplicates = 0

        val epgUrls = parser.parse(input, stats) { header, entries ->
            for (entry in entries) {
                // Gleiche StableId (Typ + URL) innerhalb eines Imports: zaehlen, nur einmal einfuegen
                if (!seen.add(entry.kind.name + '\u0000' + M3uMapper.remoteKey(entry))) {
                    duplicates++
                    continue
                }
                groups.getOrPut(entry.kind) { LinkedHashMap() }.putIfAbsent(entry.groupTitle, groups[entry.kind]!!.size)
                when (entry.kind) {
                    ContentKind.LIVE -> channelWriter.add(M3uMapper.toChannel(sourceId, entry, liveOrder++).asImport(syncToken))
                    ContentKind.MOVIE -> {
                        movies++
                        vodWriter.add(M3uMapper.toVod(sourceId, entry, nowMs - movies).asEntity(syncToken))
                    }
                    ContentKind.SERIES -> {
                        series++
                        vodWriter.add(M3uMapper.toVod(sourceId, entry, nowMs - series).asEntity(syncToken))
                    }
                }
                val total = liveOrder + movies + series
                if (total % 5_000 == 0) onProgress(total)
            }
            header.epgUrls
        }
        channelWriter.flush()
        vodWriter.flush()

        val categoryImports = groups.flatMap { (kind, map) ->
            map.map { (group, order) -> M3uMapper.category(sourceId, kind, group, order).asImport(syncToken) }
        }
        categoryImports.chunked(BatchWriter.DEFAULT_BATCH_SIZE).forEach { categoryDao.upsertImports(it) }

        return PlaylistImportResult(liveOrder, movies, series, categoryImports.size, epgUrls, stats.skipped, duplicates, stats.failed)
    }
}
