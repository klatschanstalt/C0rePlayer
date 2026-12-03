package com.c0replayer.core.database

import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.common.text.TextNormalizer
import com.c0replayer.core.database.entity.ChannelImport
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.database.util.writeInBatches
import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.SourceType
import com.google.common.truth.Truth.assertThat
import java.nio.file.Files
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test

class JvmDatabaseTest {
    private lateinit var db: C0reDatabase
    private var sourceId = 0L

    @Before
    fun setUp() = runBlocking<Unit> {
        db = C0reDatabase.inMemory()
        sourceId = db.sourceDao().insert(source())
    }

    @After
    fun tearDown() = db.close()

    private fun source() = SourceEntity(
        name = "Test", type = SourceType.M3U, url = "https://example.invalid/list", username = null,
        epgUrl = null, userAgent = null, epgOffsetMinutes = 0, enabled = true, sortOrder = 0,
        lastSyncedAt = null, createdAt = 0,
    )

    private fun channel(i: Int, name: String = "Channel $i") = ChannelImport(
        id = StableId.of(sourceId, "live", i), sourceId = sourceId, categoryId = null, remoteId = "$i",
        name = name, number = i, logoUrl = null, streamUrl = "https://example.invalid/$i.ts",
        epgChannelId = "ch$i", groupTitle = "General", catchupType = CatchupType.NONE, catchupDays = 0,
        catchupSource = null, sortOrder = i, syncToken = 1,
    )

    @Test
    fun fts5Search_findsByPrefixAndDiacritics() = runBlocking<Unit> {
        db.channelDao().upsertImports(listOf(channel(1, "Sky Sport Bundesliga"), channel(2, "Arte Café")))
        val search = db.searchDao()
        assertThat(search.searchChannels(TextNormalizer.toFtsQuery("sky spo")!!).map { it.name })
            .containsExactly("Sky Sport Bundesliga")
        assertThat(search.searchChannels(TextNormalizer.toFtsQuery("cafe")!!).map { it.name })
            .containsExactly("Arte Café")
        assertThat(search.searchChannels(TextNormalizer.toFtsQuery("arte")!!, sourceId = sourceId + 99)).isEmpty()
    }

    @Test
    fun batchWriter_writesLargeImportsInTransactions() = runBlocking<Unit> {
        val written = db.writeInBatches((1..5_500).asSequence().map { channel(it) }) { batch ->
            db.channelDao().upsertImports(batch)
        }
        assertThat(written).isEqualTo(5_500)
        assertThat(db.searchDao().searchChannels(TextNormalizer.toFtsQuery("channel 5499")!!).map { it.name })
            .contains("Channel 5499")
    }

    @Test
    fun defaultProfileExists() = runBlocking<Unit> {
        assertThat(db.profileDao().observeAll().first().map { it.id }).contains(1L)
    }

    @Test
    fun fileDatabase_persistsAcrossReopen() = runBlocking<Unit> {
        val dir = Files.createTempDirectory("c0re-db").toFile()
        try {
            val file = dir.resolve(C0reDatabase.NAME)
            C0reDatabase.open(file).apply {
                sourceDao().insert(source())
                close()
            }
            C0reDatabase.open(file).apply {
                assertThat(sourceDao().observeAll().first()).hasSize(1)
                close()
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
