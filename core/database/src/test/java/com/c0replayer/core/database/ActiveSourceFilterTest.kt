package com.c0replayer.core.database

import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.database.repository.ActiveSourceIdSource
import com.c0replayer.core.database.repository.SearchRepository
import com.c0replayer.core.database.repository.VodRepository
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SourceType
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Quellenfilter ("aktive Playlist") in VOD-Rails und Suche: aus = alle Quellen, an = nur die gewählte. */
@RunWith(RobolectricTestRunner::class)
class ActiveSourceFilterTest {
    private lateinit var db: C0reDatabase
    private var a = 0L
    private var b = 0L
    private val active = MutableStateFlow<Long?>(null)
    private val source = object : ActiveSourceIdSource {
        override val activeSourceId: Flow<Long?> = active
        override val currentSourceId: Long? get() = active.value
    }

    private suspend fun newSource(name: String) = db.sourceDao().insert(
        SourceEntity(
            name = name, type = SourceType.M3U, url = "https://example.invalid", username = null, epgUrl = null,
            userAgent = null, epgOffsetMinutes = 0, enabled = true, sortOrder = 0, lastSyncedAt = null, createdAt = 0,
        ),
    )

    private fun vod(id: Long, sourceId: Long, title: String) = VodItemEntity(
        id = id, sourceId = sourceId, categoryId = null, remoteId = "$id", kind = ContentKind.MOVIE, title = title,
        plot = null, posterUrl = null, backdropUrl = null, year = null, rating = null, genre = null,
        durationSec = null, streamUrl = null, containerExtension = null, addedAt = id, syncToken = 1,
    )

    @Before
    fun setUp() = runTest {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
        a = newSource("A")
        b = newSource("B")
        db.vodDao().upsertAll(listOf(vod(1, a, "Alpha Film"), vod(2, b, "Alpha Beta")))
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun recentlyAdded_filtersBySource() = runTest {
        val repo = VodRepository(db.vodDao(), db.watchProgressDao(), source)
        assertThat(repo.recentlyAdded(ContentKind.MOVIE).first().map { it.id }).containsExactly(2L, 1L)
        active.value = a
        assertThat(repo.recentlyAdded(ContentKind.MOVIE).first().map { it.id }).containsExactly(1L)
        active.value = null
        assertThat(repo.recentlyAdded(ContentKind.MOVIE).first()).hasSize(2)
    }

    @Test
    fun search_filtersBySource() = runTest {
        val repo = SearchRepository(db.searchDao(), source)
        assertThat(repo.search("alpha", 0).movies).hasSize(2)
        active.value = b
        assertThat(repo.search("alpha", 0).movies.map { it.id }).containsExactly(2L)
    }
}
