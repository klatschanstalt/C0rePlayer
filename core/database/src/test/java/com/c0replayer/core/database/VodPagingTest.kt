package com.c0replayer.core.database

import androidx.paging.PagingSource
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.database.repository.VodPageQuery
import com.c0replayer.core.database.repository.VodRepository
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SourceType
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Room-PagingSource-Abfragen der VOD-Raster: Sortierung, Ausschluss gesperrter Kategorien, Seitengrenzen. */
@RunWith(RobolectricTestRunner::class)
class VodPagingTest {
    private lateinit var db: C0reDatabase
    private lateinit var repository: VodRepository
    private var sourceId = 0L

    @Before
    fun setUp() = runTest {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
        repository = VodRepository(db.vodDao(), db.watchProgressDao())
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

    private fun vod(id: Long, title: String, kind: ContentKind = ContentKind.MOVIE, categoryId: Long? = null, addedAt: Long = id) =
        VodItemEntity(
            id = id, sourceId = sourceId, categoryId = categoryId, remoteId = "$id", kind = kind, title = title,
            plot = null, posterUrl = null, backdropUrl = null, year = null, rating = null, genre = null,
            durationSec = null, streamUrl = null, containerExtension = null, addedAt = addedAt, syncToken = 1,
        )

    private suspend fun loadAll(query: VodPageQuery, pageSize: Int = 1_000): List<VodItemEntity> {
        val result = repository.pagingSource(query).load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = pageSize, placeholdersEnabled = false),
        )
        return (result as PagingSource.LoadResult.Page).data
    }

    @Test
    fun recentlyAdded_newestFirst_onlyRequestedKind() = runTest {
        db.vodDao().upsertAll(
            listOf(
                vod(1, "Old", addedAt = 10),
                vod(2, "Newest", addedAt = 30),
                vod(3, "Middle", addedAt = 20),
                vod(4, "A Series", kind = ContentKind.SERIES, addedAt = 99),
            ),
        )
        assertThat(loadAll(VodPageQuery.RecentlyAdded(ContentKind.MOVIE)).map { it.title })
            .containsExactly("Newest", "Middle", "Old").inOrder()
        assertThat(loadAll(VodPageQuery.RecentlyAdded(ContentKind.SERIES)).map { it.title }).containsExactly("A Series")
    }

    @Test
    fun recentlyAdded_excludesRestrictedCategories_keepsUncategorized() = runTest {
        db.vodDao().upsertAll(
            listOf(
                vod(1, "Free", categoryId = 100),
                vod(2, "Locked", categoryId = 200),
                vod(3, "No category", categoryId = null),
            ),
        )
        assertThat(loadAll(VodPageQuery.RecentlyAdded(ContentKind.MOVIE, excludedCategoryIds = setOf(200))).map { it.title })
            .containsExactly("No category", "Free").inOrder()
    }

    @Test
    fun inCategory_sortsCaseInsensitive() = runTest {
        db.vodDao().upsertAll(
            listOf(
                vod(1, "beta", categoryId = 7),
                vod(2, "Alpha", categoryId = 7),
                vod(3, "Gamma", categoryId = 8),
            ),
        )
        assertThat(loadAll(VodPageQuery.InCategory(7)).map { it.title }).containsExactly("Alpha", "beta").inOrder()
    }

    @Test
    fun paging_loadsLargeCatalogInPages() = runTest {
        db.vodDao().upsertAll((1L..250L).map { vod(it, "Title $it") })
        val result = repository.pagingSource(VodPageQuery.RecentlyAdded(ContentKind.MOVIE)).load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 60, placeholdersEnabled = false),
        ) as PagingSource.LoadResult.Page
        assertThat(result.data).hasSize(60)
        assertThat(result.data.first().id).isEqualTo(250L)
        assertThat(result.nextKey).isNotNull()
    }
}
