package com.c0replayer.core.database

import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.common.text.TextNormalizer
import com.c0replayer.core.database.entity.ChannelImport
import com.c0replayer.core.database.entity.EpgProgramEntity
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.database.entity.WatchProgressEntity
import com.c0replayer.core.database.fts.FtsSchema
import com.c0replayer.core.database.fts.detectExistingMode
import com.c0replayer.core.database.util.writeInBatches
import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.SourceType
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
class C0reDatabaseTest {
    private lateinit var db: C0reDatabase
    private var sourceId = 0L

    @Before
    fun setUp() = runTest {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
        sourceId = db.sourceDao().insert(
            SourceEntity(
                name = "Test", type = SourceType.M3U, url = "https://example.invalid/list", username = null,
                epgUrl = null, userAgent = null, epgOffsetMinutes = 0, enabled = true, sortOrder = 0,
                lastSyncedAt = null, createdAt = 0,
            ),
        )
    }

    @After
    fun tearDown() = db.close()

    private fun channel(i: Int, name: String = "Channel $i", group: String = "General", token: Long = 1) = ChannelImport(
        id = StableId.of(sourceId, "live", i), sourceId = sourceId, categoryId = null, remoteId = "$i",
        name = name, number = i, logoUrl = null, streamUrl = "https://example.invalid/$i.ts",
        epgChannelId = "ch$i", groupTitle = group, catchupType = CatchupType.NONE, catchupDays = 0,
        catchupSource = null, sortOrder = i, syncToken = token,
    )

    @Test
    fun ftsTablesAreInstalled() {
        val mode = FtsSchema.detectExistingMode(db.openHelper.writableDatabase)
        println("FTS mode: $mode")
        assertThat(mode).isNotNull()
    }

    @Test
    fun channelSearch_findsByPrefixAndDiacritics() = runTest {
        db.channelDao().upsertImports(
            listOf(
                channel(1, "Sky Sport Bundesliga", "Sport"),
                channel(2, "Das Erste HD", "Öffentlich"),
                channel(3, "Arte Café", "Kultur"),
            ),
        )
        val search = db.searchDao()
        assertThat(search.searchChannels(TextNormalizer.toFtsQuery("sky spo")!!).map { it.name })
            .containsExactly("Sky Sport Bundesliga")
        assertThat(search.searchChannels(TextNormalizer.toFtsQuery("cafe")!!).map { it.name })
            .containsExactly("Arte Café")
        assertThat(search.searchChannels(TextNormalizer.toFtsQuery("offentlich")!!)).hasSize(1)
    }

    @Test
    fun ftsIndex_followsUpdatesAndDeletes() = runTest {
        val dao = db.channelDao()
        dao.upsertImports(listOf(channel(1, "Old Name")))
        dao.upsertImports(listOf(channel(1, "New Name", token = 2)))
        val search = db.searchDao()
        assertThat(search.searchChannels("old*")).isEmpty()
        assertThat(search.searchChannels("new*")).hasSize(1)

        assertThat(dao.deleteStale(sourceId, syncToken = 3)).isEqualTo(1)
        assertThat(search.searchChannels("new*")).isEmpty()
    }

    @Test
    fun reimport_preservesFavorites() = runTest {
        val dao = db.channelDao()
        dao.upsertImports(listOf(channel(1)))
        val id = StableId.of(sourceId, "live", 1)
        db.profileDao().insert(com.c0replayer.core.database.entity.ProfileEntity(name = "Zweit"))
        assertThat(db.favoriteDao().toggle(1, id)).isTrue()
        dao.upsertImports(listOf(channel(1, "Renamed", token = 2)))
        val reloaded = dao.getById(id)!!
        assertThat(reloaded.name).isEqualTo("Renamed")
        assertThat(db.favoriteDao().observeChannels(1).first().map { it.name }).containsExactly("Renamed")
        assertThat(db.favoriteDao().observeChannels(2).first()).isEmpty()
        // Profil loeschen entfernt dessen Favoriten (Kaskade).
        db.favoriteDao().toggle(2, id)
        db.profileDao().delete(2)
        assertThat(db.favoriteDao().observeIds(2).first()).isEmpty()
        assertThat(db.favoriteDao().observeIds(1).first()).containsExactly(id)
    }

    @Test
    fun alternativesFor_returnsSameEpgIdPreferringOtherSources() = runTest {
        val otherSource = db.sourceDao().insert(
            SourceEntity(
                name = "Backup", type = SourceType.M3U, url = "https://backup.example.invalid/list", username = null,
                epgUrl = null, userAgent = null, epgOffsetMinutes = 0, enabled = true, sortOrder = 1,
                lastSyncedAt = null, createdAt = 0,
            ),
        )
        val dao = db.channelDao()
        dao.upsertImports(
            listOf(
                channel(1).copy(epgChannelId = "das.erste"),
                channel(2).copy(epgChannelId = "das.erste", sortOrder = 0),
                channel(3).copy(epgChannelId = "zdf"),
                channel(4).copy(
                    id = StableId.of(otherSource, "live", 4), sourceId = otherSource, epgChannelId = "das.erste", sortOrder = 9,
                ),
            ),
        )
        val alternatives = dao.alternativesFor(
            epgId = "das.erste", excludeId = StableId.of(sourceId, "live", 1), preferOtherThanSourceId = sourceId, limit = 10,
        )
        // Andere Quelle zuerst (trotz höherem sortOrder), Ausgangssender und fremde EPG-IDs nie.
        assertThat(alternatives.map { it.remoteId }).containsExactly("4", "2").inOrder()
    }

    @Test
    fun batchWriter_insertsLargeStreamsInChunks() = runTest {
        val chunks = mutableListOf<Int>()
        val written = db.writeInBatches((1..5_500).asSequence().map { channel(it) }) { batch ->
            chunks += batch.size
            db.channelDao().upsertImports(batch)
        }
        assertThat(written).isEqualTo(5_500)
        assertThat(chunks).containsExactly(1000, 1000, 1000, 1000, 1000, 500).inOrder()
        assertThat(db.channelDao().countBySource(sourceId)).isEqualTo(5_500)
        assertThat(db.searchDao().searchChannels("channel* 5499*")).hasSize(1)
    }

    @Test
    fun epg_windowQueryAndSportEvents() = runTest {
        db.channelDao().upsertImports(listOf(channel(1, "Sky Sport"), channel(2, "News")))
        val hour = 3_600_000L
        fun program(ch: String, start: Long, title: String, sport: Boolean = false) = EpgProgramEntity(
            id = StableId.of(sourceId, ch, start), sourceId = sourceId, epgChannelId = ch, startMs = start,
            endMs = start + hour, title = title, subtitle = null, description = null, category = null,
            iconUrl = null, episodeNum = null, isSportEvent = sport, isLive = sport, syncToken = 1,
        )
        db.epgDao().upsertAll(
            listOf(
                program("ch1", 0, "Vorbericht"),
                program("ch1", hour, "Bayern - Dortmund", sport = true),
                program("ch2", hour, "Tagesschau"),
                program("ch2", 5 * hour, "Spätnachrichten"),
            ),
        )
        val window = db.epgDao().getInWindow(listOf("ch1", "ch2"), windowStart = hour / 2, windowEnd = 2 * hour)
        assertThat(window.map { it.title }).containsExactly("Vorbericht", "Bayern - Dortmund", "Tagesschau")

        val events = db.epgDao().observeSportEvents(now = 0, until = 10 * hour).first()
        assertThat(events).hasSize(1)
        assertThat(events.first().channel.name).isEqualTo("Sky Sport")
        assertThat(events.first().program.title).isEqualTo("Bayern - Dortmund")

        assertThat(db.searchDao().searchPrograms("dortm*", fromMs = 0)).hasSize(1)
        assertThat(db.searchDao().searchPrograms("spatnach*", fromMs = 0)).hasSize(1)
        assertThat(db.epgDao().deleteEndedBefore(hour + 1)).isEqualTo(1)
    }

    @Test
    fun vodSearch_filtersByKind() = runTest {
        fun vod(i: Int, title: String, kind: ContentKind) = VodItemEntity(
            id = StableId.of(sourceId, kind, i), sourceId = sourceId, categoryId = null, remoteId = "$i", kind = kind,
            title = title, plot = null, posterUrl = null, backdropUrl = null, year = 2020, rating = null,
            genre = "Drama", durationSec = null, streamUrl = null, containerExtension = "mkv", addedAt = i.toLong(),
            syncToken = 1,
        )
        db.vodDao().upsertAll(listOf(vod(1, "The Matrix", ContentKind.MOVIE), vod(2, "Matrix Reloaded Series", ContentKind.SERIES)))
        assertThat(db.searchDao().searchVod("matrix*", ContentKind.MOVIE).map { it.title }).containsExactly("The Matrix")
        assertThat(db.searchDao().searchVod("drama*", ContentKind.SERIES)).hasSize(1)
        assertThat(db.vodDao().observeRecentlyAdded(ContentKind.MOVIE).first()).hasSize(1)
    }

    @Test
    fun continueWatching_excludesCompleted() = runTest {
        val dao = db.watchProgressDao()
        dao.upsert(WatchProgressEntity("movie:1", ProgressType.MOVIE, 1, "A", null, "u", 1_000, 10_000, 2, false))
        dao.upsert(WatchProgressEntity("movie:2", ProgressType.MOVIE, 2, "B", null, "u", 9_900, 10_000, 3, true))
        assertThat(dao.observeContinueWatching(1L).first().map { it.contentKey }).containsExactly("movie:1")
    }

    @Test
    fun progress_isSeparatedPerProfile() = runTest {
        val dao = db.watchProgressDao()
        dao.upsert(WatchProgressEntity("movie:1", ProgressType.MOVIE, 1, "A", null, "u", 1_000, 10_000, 2, false, profileId = 1))
        dao.upsert(WatchProgressEntity("movie:1", ProgressType.MOVIE, 1, "A", null, "u", 7_000, 10_000, 3, false, profileId = 2))
        assertThat(dao.get(1L, "movie:1")?.positionMs).isEqualTo(1_000L)
        assertThat(dao.get(2L, "movie:1")?.positionMs).isEqualTo(7_000L)
        assertThat(dao.observeByKeys(2L, listOf("movie:1")).first()).hasSize(1)
        dao.delete(2L, "movie:1")
        assertThat(dao.get(2L, "movie:1")).isNull()
        assertThat(dao.get(1L, "movie:1")).isNotNull()
        dao.deleteForProfile(1L)
        assertThat(dao.observeContinueWatching(1L).first()).isEmpty()
    }

    @Test
    fun categoryReimport_keepsCustomization() = runTest {
        val dao = db.categoryDao()
        val catId = StableId.of(sourceId, "cat", "1")
        val import = com.c0replayer.core.database.entity.CategoryImport(catId, sourceId, "1", "Sport", ContentKind.LIVE, 5, 1)
        dao.upsertImports(listOf(import))
        dao.rename(catId, "Mein Sport")
        dao.setLocked(catId, true)
        dao.upsertImports(listOf(import.copy(name = "Sports", syncToken = 2)))
        val cat = dao.getById(catId)!!
        assertThat(cat.customName).isEqualTo("Mein Sport")
        assertThat(cat.isLocked).isTrue()
        assertThat(cat.name).isEqualTo("Sports")
        assertThat(dao.observeLockedIds().first()).containsExactly(catId)
    }
}

@RunWith(RobolectricTestRunner::class)
class SearchRepositoryTest {
    @Test
    fun searchesAllIndexesAtOnce() = runTest {
        val db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
        try {
            val sourceId = db.sourceDao().insert(
                SourceEntity(name = "S", type = SourceType.M3U, url = "https://example.invalid", username = null, epgUrl = null,
                    userAgent = null, epgOffsetMinutes = 0, enabled = true, sortOrder = 0, lastSyncedAt = null, createdAt = 0),
            )
            db.channelDao().upsertImports(listOf(ChannelImport(1, sourceId, null, "1", "Champions TV", null, null, "u", "c1", "Sport", CatchupType.NONE, 0, null, 0, 1)))
            db.epgDao().upsertAll(listOf(EpgProgramEntity(2, sourceId, "c1", 1000, 5000, "Champions League Live", null, null, null, null, null, true, true, 1)))
            db.vodDao().upsertAll(listOf(VodItemEntity(3, sourceId, null, "3", ContentKind.MOVIE, "Champions", null, null, null, 2018, null, "Drama", null, "u", "mp4", 0, 1)))
            val results = com.c0replayer.core.database.repository.SearchRepository(db.searchDao()).search("champ", nowMs = 2000)
            assertThat(results.channels).hasSize(1)
            assertThat(results.programs).hasSize(1)
            assertThat(results.movies.single().subtitle).isEqualTo("2018 · Drama")
            assertThat(results.series).isEmpty()
            assertThat(com.c0replayer.core.database.repository.SearchRepository(db.searchDao()).search("  ", 0).isEmpty).isTrue()
        } finally {
            db.close()
        }
    }
}
