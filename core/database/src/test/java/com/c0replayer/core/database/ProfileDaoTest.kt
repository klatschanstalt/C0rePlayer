package com.c0replayer.core.database

import com.c0replayer.core.database.dao.ProfileDao
import com.c0replayer.core.database.entity.ProfileEntity
import com.c0replayer.core.database.entity.WatchProgressEntity
import com.c0replayer.core.model.ProgressType
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ProfileDaoTest {
    private lateinit var db: C0reDatabase
    private lateinit var dao: ProfileDao

    @Before
    fun setUp() {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
        dao = db.profileDao()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun defaultProfile_existsOnFreshDatabase() = runTest {
        val all = dao.getAll()
        assertThat(all.map { it.id }).containsExactly(1L)
        assertThat(all.single().isKids).isFalse()
    }

    @Test
    fun defaultProfile_cannotBeDeleted_othersCan() = runTest {
        val kid = dao.insert(ProfileEntity(name = "Kind", isKids = true))
        assertThat(kid).isGreaterThan(1L)
        assertThat(dao.delete(1L)).isEqualTo(0)
        assertThat(dao.delete(kid)).isEqualTo(1)
        assertThat(dao.getAll().map { it.id }).containsExactly(1L)
    }

    @Test
    fun deletingProfile_movesProgressToDefault() = runTest {
        val id = dao.insert(ProfileEntity(name = "Gast"))
        db.watchProgressDao().upsert(
            WatchProgressEntity("movie:1", ProgressType.MOVIE, 1, "A", null, "u", 1_000, 10_000, 2, false, profileId = id),
        )
        dao.reassignProgressToDefault(id)
        dao.delete(id)
        assertThat(db.watchProgressDao().get("movie:1")?.profileId).isEqualTo(1L)
    }
}
