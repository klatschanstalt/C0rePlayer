package com.c0replayer.core.data.sync

import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.entity.EpgProgramEntity
import com.c0replayer.core.database.util.BatchWriter
import com.c0replayer.core.parsers.xmltv.SportEventClassifier
import com.c0replayer.core.parsers.xmltv.XmltvParseStats
import com.c0replayer.core.parsers.xmltv.XmltvParser
import com.c0replayer.core.parsers.xmltv.XmltvProgramme
import java.io.InputStream
import javax.inject.Inject

/**
 * Importiert XMLTV streamend in die Datenbank. Nur Sendungen von Sendern, die tatsächlich in einer Playlist
 * vorkommen, werden gespeichert (spart bei großen EPG-Dateien den Großteil an Speicherplatz).
 */
class EpgImporter @Inject constructor(
    private val database: C0reDatabase,
    private val parser: XmltvParser,
    private val classifier: SportEventClassifier,
) {
    suspend fun import(
        sourceId: Long,
        input: InputStream,
        knownChannelIds: Set<String>,
        syncToken: Long,
        offsetMinutes: Int,
        stats: XmltvParseStats? = null,
        onProgress: (Int) -> Unit = {},
    ): Int {
        val dao = database.epgDao()
        val writer = BatchWriter<EpgProgramEntity>(database) { dao.upsertAll(it) }
        val lowerKnown = knownChannelIds.mapTo(HashSet()) { it.lowercase() }
        val canonical = knownChannelIds.associateBy { it.lowercase() }
        parser.parse(input, offsetMinutes, stats = stats) { items ->
            for (item in items) {
                if (item !is XmltvProgramme) continue
                val key = item.channelId.lowercase()
                if (lowerKnown.isNotEmpty() && key !in lowerKnown) continue
                val channelId = canonical[key] ?: item.channelId
                writer.add(toEntity(sourceId, channelId, item, syncToken))
                if (writer.written % 5_000 == 0 && writer.written > 0) onProgress(writer.written)
            }
        }
        writer.flush()
        return writer.written
    }

    private fun toEntity(sourceId: Long, channelId: String, p: XmltvProgramme, syncToken: Long): EpgProgramEntity {
        val classification = classifier.classify(p)
        return EpgProgramEntity(
            id = StableId.of(sourceId, channelId, p.startMs),
            sourceId = sourceId,
            epgChannelId = channelId,
            startMs = p.startMs,
            endMs = p.endMs,
            title = p.title,
            subtitle = p.subtitle,
            description = p.description,
            category = p.categories.firstOrNull(),
            iconUrl = p.iconUrl,
            episodeNum = p.episodeNum,
            isSportEvent = classification.isSport,
            isLive = classification.isLive,
            syncToken = syncToken,
        )
    }
}
