package com.c0replayer.core.data.sync

import com.c0replayer.core.common.url.SourceUrls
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
    /** `false`, wenn der `#EXTM3U`-Kopf fehlte (Import erfolgte trotzdem, da gültige Einträge vorlagen). */
    val headerPresent: Boolean = true,
    /** Aus Stream-URLs entnommene Zugangsdaten (die URLs wurden durch Platzhalter ersetzt). */
    val credentials: SourceUrls.EmbeddedCredentials? = null,
    /** Einträge mit abweichenden Zugangsdaten (nicht ersetzbar, da pro Quelle nur ein Satz gespeichert wird). */
    val unsanitized: Int = 0,
)

/**
 * M3U-Import: Streaming-Parser → Batches à 1.000 → Room. Kategorien werden aus `group-title` abgeleitet.
 *
 * Wirft [PlaylistRejectedException] bei HTML/JSON-Antworten, bei fehlendem Kopf ohne gültige Einträge sowie bei
 * 0 Einträgen für eine bereits bestückte Quelle. Der Aufrufer führt den Import zusammen mit dem Aufräumen in
 * EINER Transaktion aus, damit Abbrüche/Ablehnungen den bisherigen Bestand unangetastet lassen.
 * Eingebettete Zugangsdaten (Userinfo, Xtream-Pfad, `username`/`password`) werden durch Platzhalter ersetzt;
 * die IDs bleiben aus der Original-URL abgeleitet (Favoriten/Fortschritt bleiben erhalten).
 */
class PlaylistImporter @Inject constructor(
    private val database: C0reDatabase,
    private val parser: M3uParser,
) {
    suspend fun import(sourceId: Long, rawInput: InputStream, syncToken: Long, nowMs: Long, onProgress: (Int) -> Unit = {}): PlaylistImportResult {
        val (input, head) = PlaylistPlausibility.peek(rawInput)
        if (PlaylistPlausibility.looksLikeNonPlaylist(head)) throw PlaylistRejectedException(PlaylistPlausibility.NOT_A_PLAYLIST)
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
        var credentials: SourceUrls.EmbeddedCredentials? = null
        var unsanitized = 0
        var declared = false

        val epgUrls = parser.parse(input, stats) { header, entries ->
            declared = header.declared
            for (entry in entries) {
                // Gleiche StableId (Typ + URL) innerhalb eines Imports: zaehlen, nur einmal einfuegen
                if (!seen.add(entry.kind.name + '\u0000' + M3uMapper.remoteKey(entry))) {
                    duplicates++
                    continue
                }
                // Zugangsdaten aus der URL entfernen (Platzhalter); eine Quelle speichert genau einen Satz.
                var safeUrl = entry.url
                val template = SourceUrls.sanitizeM3uUrl(entry.url)
                if (template != null) {
                    if (credentials == null) credentials = template.credentials
                    if (credentials == template.credentials) {
                        safeUrl = SourceUrls.m3u(sourceId, template.template)
                    } else {
                        unsanitized++
                    }
                }
                groups.getOrPut(entry.kind) { LinkedHashMap() }.putIfAbsent(entry.groupTitle, groups[entry.kind]!!.size)
                when (entry.kind) {
                    ContentKind.LIVE -> channelWriter.add(M3uMapper.toChannel(sourceId, entry, liveOrder++).let { it.copy(remoteId = safeUrl, streamUrl = safeUrl) }.asImport(syncToken))
                    ContentKind.MOVIE -> {
                        movies++
                        vodWriter.add(M3uMapper.toVod(sourceId, entry, nowMs - movies).let { it.copy(remoteId = safeUrl, streamUrl = safeUrl) }.asEntity(syncToken))
                    }
                    ContentKind.SERIES -> {
                        series++
                        vodWriter.add(M3uMapper.toVod(sourceId, entry, nowMs - series).let { it.copy(remoteId = safeUrl, streamUrl = safeUrl) }.asEntity(syncToken))
                    }
                }
                val total = liveOrder + movies + series
                if (total % 5_000 == 0) onProgress(total)
            }
            header.epgUrls
        }
        val total = liveOrder + movies + series
        if (total == 0) {
            if (!declared) throw PlaylistRejectedException(PlaylistPlausibility.NOT_A_PLAYLIST)
            if (database.channelDao().countBySource(sourceId) + database.vodDao().countBySource(sourceId) > 0) {
                throw PlaylistRejectedException(PlaylistPlausibility.EMPTY_KEEP)
            }
        }
        channelWriter.flush()
        vodWriter.flush()

        val categoryImports = groups.flatMap { (kind, map) ->
            map.map { (group, order) -> M3uMapper.category(sourceId, kind, group, order).asImport(syncToken) }
        }
        categoryImports.chunked(BatchWriter.DEFAULT_BATCH_SIZE).forEach { categoryDao.upsertImports(it) }

        return PlaylistImportResult(liveOrder, movies, series, categoryImports.size, epgUrls, stats.skipped, duplicates, stats.failed, declared, credentials, unsanitized)
    }
}
