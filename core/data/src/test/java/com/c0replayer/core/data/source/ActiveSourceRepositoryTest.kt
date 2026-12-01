package com.c0replayer.core.data.source

import com.c0replayer.core.data.DataTestSupport
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.SourceType
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ActiveSourceRepositoryTest {
    private lateinit var db: C0reDatabase

    @Before
    fun setUp() {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
    }

    @After
    fun tearDown() = db.close()

    private suspend fun addSource(name: String): Long = db.sourceDao().insert(
        SourceEntity(
            name = name, type = SourceType.M3U, url = "https://example.invalid", username = null, epgUrl = null,
            userAgent = null, epgOffsetMinutes = 0, enabled = true, sortOrder = 0, lastSyncedAt = null, createdAt = 0,
        ),
    )

    private fun TestScope.prefs() = UserPreferencesRepository(DataTestSupport.preferencesStore(backgroundScope))

    private fun repo(prefs: UserPreferencesRepository) = ActiveSourceRepository(prefs, db.sourceDao()) { null }

    @Test
    fun defaultIsAllSources() = runTest {
        val r = repo(prefs())
        assertThat(r.activeSourceId.first()).isNull()
    }

    @Test
    fun setActive_filtersAndPersists() = runTest {
        val p = prefs()
        val a = addSource("A")
        addSource("B")
        val r = repo(p)
        r.setActiveSource(a)
        assertThat(r.activeSourceId.first()).isEqualTo(a)
        assertThat(r.currentSourceId).isEqualTo(a)
        assertThat(p.activeSourceId.first()).isEqualTo(a)
        // neue Instanz liest den persistierten Wert
        assertThat(repo(p).activeSourceId.first()).isEqualTo(a)
        r.setActiveSource(null)
        assertThat(r.activeSourceId.first()).isNull()
        assertThat(p.activeSourceId.first()).isNull()
    }

    @Test
    fun deletingActiveSource_resetsToAll() = runTest {
        val p = prefs()
        val a = addSource("A")
        val r = repo(p)
        r.setActiveSource(a)
        assertThat(r.activeSourceId.first()).isEqualTo(a)
        db.sourceDao().delete(a)
        assertThat(r.activeSourceId.first()).isNull()
        assertThat(p.activeSourceId.first()).isNull()
    }

    @Test
    fun sources_listsSummaries() = runTest {
        val r = repo(prefs())
        addSource("A")
        val list = r.sources.first()
        assertThat(list.map { it.name }).containsExactly("A")
        assertThat(list.single().channelCount).isEqualTo(0)
    }
}
