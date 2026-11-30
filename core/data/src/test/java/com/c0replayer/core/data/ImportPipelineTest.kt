package com.c0replayer.core.data

import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.parsers.m3u.M3uParser
import com.c0replayer.core.parsers.xmltv.SportEventClassifier
import com.c0replayer.core.parsers.xmltv.XmltvParser
import com.c0replayer.core.data.sync.EpgImporter
import com.c0replayer.core.data.sync.PlaylistImporter
import com.c0replayer.core.data.sync.SourceContentResolver
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ImportPipelineTest {
    private lateinit var db: C0reDatabase
    private var sourceId = 0L

    @Before
    fun setUp() = runTest {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
        sourceId = db.sourceDao().insert(
            SourceEntity(name = "Test", type = SourceType.M3U, url = "https://example.invalid/list.m3u", username = null, epgUrl = null,
                userAgent = null, epgOffsetMinutes = 0, enabled = true, sortOrder = 0, lastSyncedAt = null, createdAt = 0),
        )
    }

    @After
    fun tearDown() = db.close()

    private fun playlist(channels: Int, extra: String = ""): String = buildString {
        appendLine("""#EXTM3U url-tvg="https://epg.example.invalid/guide.xml"""")
        for (i in 0 until channels) {
            appendLine("""#EXTINF:-1 tvg-id="ch$i" group-title="Gruppe ${i % 3}",Sender $i""")
            appendLine("https://stream.example.invalid/live/$i.ts")
        }
        append(extra)
    }

    @Test
    fun playlistImport_createsChannelsCategoriesVodAndIsIdempotent() = runTest {
        val importer = PlaylistImporter(db, M3uParser())
        val vod = """
            #EXTINF:-1 group-title="Filme",Ein Film
            https://stream.example.invalid/movie/u/p/1.mkv
            #EXTINF:-1 group-title="Serien",Eine Serie S01E01
            https://stream.example.invalid/series/u/p/2.mp4
        """.trimIndent()
        val result = importer.import(sourceId, playlist(2_500, "\n" + vod).byteInputStream(), syncToken = 1, nowMs = 1_000)
        assertThat(result.channels).isEqualTo(2_500)
        assertThat(result.movies).isEqualTo(1)
        assertThat(result.series).isEqualTo(1)
        assertThat(result.categories).isEqualTo(5)
        assertThat(result.epgUrls).containsExactly("https://epg.example.invalid/guide.xml")
        assertThat(db.channelDao().countBySource(sourceId)).isEqualTo(2_500)
        assertThat(db.searchDao().searchChannels("sender* 2499*")).hasSize(1)

        // Favorit setzen, erneut importieren (weniger Sender) → Favorit bleibt, veraltete Sender verschwinden
        val firstId = db.channelDao().observeVisible().first().first { it.name == "Sender 0" }.id
        db.favoriteDao().toggle(1, firstId)
        importer.import(sourceId, playlist(10).byteInputStream(), syncToken = 2, nowMs = 2_000)
        assertThat(db.channelDao().deleteStale(sourceId, 2)).isEqualTo(2_490)
        assertThat(db.favoriteDao().observeIds(1).first()).containsExactly(firstId)
        assertThat(db.categoryDao().observeByKind(ContentKind.LIVE).first()).hasSize(3)
    }

    @Test
    fun epgImport_keepsOnlyKnownChannelsAndClassifiesSport() = runTest {
        PlaylistImporter(db, M3uParser()).import(sourceId, playlist(2).byteInputStream(), 1, 0)
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <programme start="20250101180000 +0000" stop="20250101200000 +0000" channel="CH0"><title>FC A vs. FC B</title><category>Fußball</category></programme>
              <programme start="20250101200000 +0000" stop="20250101210000 +0000" channel="ch1"><title>Nachrichten</title></programme>
              <programme start="20250101200000 +0000" stop="20250101210000 +0000" channel="unbekannt"><title>Ignoriert</title></programme>
            </tv>
        """.trimIndent()
        val importer = EpgImporter(db, XmltvParser(), SportEventClassifier())
        val known = db.channelDao().epgIdsForSource(sourceId).toSet()
        val count = importer.import(sourceId, xml.byteInputStream(), known, syncToken = 1, offsetMinutes = 0)
        assertThat(count).isEqualTo(2)
        val programs = db.epgDao().getInWindow(listOf("ch0", "ch1"), 0, Long.MAX_VALUE)
        assertThat(programs.map { it.epgChannelId }).containsExactly("ch0", "ch1") // Groß-/Kleinschreibung normalisiert
        assertThat(programs.first { it.epgChannelId == "ch0" }.isSportEvent).isTrue()
        assertThat(db.searchDao().searchPrograms("nachricht*", 0)).hasSize(1)
    }

    @Test
    fun stremioStreamUrlParsing() {
        val parsed = SourceContentResolver.parseStremioStreamUrl("https://addon.example.invalid/abc/stream/series/tt123%3A1%3A2.json")
        assertThat(parsed).isEqualTo(Triple("https://addon.example.invalid/abc", "series", "tt123:1:2"))
        assertThat(SourceContentResolver.isStremioStreamEndpoint("https://addon.example.invalid/stream/movie/tt1.json")).isTrue()
        assertThat(SourceContentResolver.isStremioStreamEndpoint("https://cdn.example.invalid/video.mp4")).isFalse()
        assertThat(SourceContentResolver.parseStremioStreamUrl("https://x.example.invalid/nothing")).isNull()
    }

    @Test
    fun playlistImport_countsDuplicatesAndSkipped() = runTest {
        val importer = PlaylistImporter(db, M3uParser())
        val text = playlist(3, "#EXTINF:-1,Doppelt\nhttps://stream.example.invalid/live/1.ts\nmuell\n")
        val result = importer.import(sourceId, text.byteInputStream(), syncToken = 1, nowMs = 1_000)
        assertThat(result.channels).isEqualTo(3)
        assertThat(result.duplicates).isEqualTo(1)
        assertThat(result.skipped).isEqualTo(1)
        assertThat(db.channelDao().countBySource(sourceId)).isEqualTo(3)
    }

    @Test
    fun playlistImport_countsInvalidUrlsAsFailed() = runTest {
        val importer = PlaylistImporter(db, M3uParser())
        val text = "#EXTM3U\n#EXTINF:-1,Gut\nhttps://stream.example.invalid/live/1.ts\n#EXTINF:-1,Kaputt\n1nvalid://x.example.invalid/a\n#EXTINF:-1,Leer\nhttp://\n"
        val result = importer.import(sourceId, text.byteInputStream(), syncToken = 1, nowMs = 1_000)
        assertThat(result.channels).isEqualTo(1)
        assertThat(result.failed).isEqualTo(2)
        assertThat(result.skipped).isEqualTo(0)
    }

    @Test
    fun epgImport_countsProgrammesWithBadTimeAsFailed() = runTest {
        val xml = """<tv>
            <programme start="kaputt" stop="20240101130000 +0000" channel="ch0"><title>A</title></programme>
            <programme start="20240101120000 +0000" stop="20240101130000 +0000" channel="ch0"></programme>
        </tv>"""
        val stats = com.c0replayer.core.parsers.xmltv.XmltvParseStats()
        val importer = EpgImporter(db, XmltvParser(), SportEventClassifier())
        val count = importer.import(sourceId, xml.byteInputStream(), setOf("ch0"), syncToken = 1, offsetMinutes = 0, stats = stats)
        assertThat(count).isEqualTo(0)
        assertThat(stats.failed).isEqualTo(1)
        assertThat(stats.skipped).isEqualTo(1)
    }
}
