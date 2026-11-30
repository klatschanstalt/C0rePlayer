package com.c0replayer.core.data.profile

import com.c0replayer.core.data.DataTestSupport
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.datastore.BootClock
import com.c0replayer.core.datastore.ParentalControl
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.datastore.crypto.PinHasher
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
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
class ProfileRepositoryTest {
    private lateinit var db: C0reDatabase

    @Before
    fun setUp() {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
    }

    @After
    fun tearDown() = db.close()

    private class Fixture(val repo: ProfileRepository, val parental: ParentalControl, val prefs: UserPreferencesRepository)

    private fun TestScope.fixture(): Fixture {
        val prefs = UserPreferencesRepository(DataTestSupport.preferencesStore(backgroundScope))
        val parental = ParentalControl(
            DataTestSupport.secureStore(backgroundScope),
            PinHasher(iterations = 1_000),
            { 1_000_000L },
            object : BootClock {
                override fun elapsedRealtimeMs(): Long = 50_000L
                override fun bootCount(): Int = 7
            },
        )
        return Fixture(ProfileRepository(db.profileDao(), db.favoriteDao(), prefs, parental), parental, prefs)
    }

    @Test
    fun startsWithDefaultProfile_active() = runTest {
        val f = fixture()
        assertThat(f.repo.profiles.first().map { it.id }).containsExactly(1L)
        assertThat(f.repo.activeProfile.first().isDefault).isTrue()
    }

    @Test
    fun create_validatesNames() = runTest {
        val f = fixture()
        assertThat(f.repo.create("   ", false)).isEqualTo(ProfileResult.InvalidName)
        assertThat(f.repo.create("Anna", false)).isEqualTo(ProfileResult.Done)
        assertThat(f.repo.create("anna", true)).isEqualTo(ProfileResult.DuplicateName)
        assertThat(f.repo.create("x".repeat(100), false)).isEqualTo(ProfileResult.Done)
        assertThat(f.repo.profiles.first().maxOf { it.name.length }).isEqualTo(Profile.MAX_NAME_LENGTH)
    }

    @Test
    fun renameAndSwitch() = runTest {
        val f = fixture()
        f.repo.create("Anna", false)
        val anna = f.repo.profiles.first().single { it.name == "Anna" }
        assertThat(f.repo.update(anna.id, "Berta", false)).isEqualTo(ProfileResult.Done)
        assertThat(f.repo.switchTo(anna.id)).isEqualTo(ProfileResult.Done)
        assertThat(f.repo.activeProfile.first().name).isEqualTo("Berta")
        assertThat(f.repo.switchTo(999)).isEqualTo(ProfileResult.NotFound)
    }

    @Test
    fun defaultProfile_cannotBeDeleted_activeDeletionFallsBack() = runTest {
        val f = fixture()
        assertThat(f.repo.delete(Profile.DEFAULT_ID)).isEqualTo(ProfileResult.CannotDeleteDefault)
        f.repo.create("Anna", false)
        val anna = f.repo.profiles.first().single { it.name == "Anna" }
        f.repo.switchTo(anna.id)
        assertThat(f.repo.delete(anna.id)).isEqualTo(ProfileResult.Done)
        assertThat(f.repo.activeProfile.first().isDefault).isTrue()
    }

    @Test
    fun leavingKidsProfile_requiresPin() = runTest {
        val f = fixture()
        f.parental.setPin("2468")
        f.repo.create("Kind", true)
        val kid = f.repo.profiles.first().single { it.isKids }
        assertThat(f.repo.switchTo(kid.id)).isEqualTo(ProfileResult.Done) // Eintritt ohne PIN

        assertThat(f.repo.switchTo(Profile.DEFAULT_ID)).isEqualTo(ProfileResult.PinRequired)
        assertThat(f.repo.switchTo(Profile.DEFAULT_ID, "0000")).isInstanceOf(ProfileResult.WrongPin::class.java)
        assertThat(f.repo.activeProfile.first().id).isEqualTo(kid.id)
        // Aktives Kinderprofil darf weder gelöscht noch entschärft werden, ohne PIN.
        assertThat(f.repo.delete(kid.id)).isEqualTo(ProfileResult.PinRequired)
        assertThat(f.repo.update(kid.id, "Kind", false)).isEqualTo(ProfileResult.PinRequired)

        assertThat(f.repo.switchTo(Profile.DEFAULT_ID, "2468")).isEqualTo(ProfileResult.Done)
        assertThat(f.repo.activeProfile.first().isDefault).isTrue()
    }

    @Test
    fun leavingKidsProfile_withoutPinSet_isFree() = runTest {
        val f = fixture()
        f.repo.create("Kind", true)
        val kid = f.repo.profiles.first().single { it.isKids }
        f.repo.switchTo(kid.id)
        assertThat(f.repo.switchTo(Profile.DEFAULT_ID)).isEqualTo(ProfileResult.Done)
    }

    @Test
    fun kidsFilter_hidesLockedCategoriesOnly() {
        val cats = listOf(
            Category(1, 1, "a", "Kinder", kind = ContentKind.LIVE),
            Category(2, 1, "b", "Erwachsene", kind = ContentKind.LIVE, isLocked = true),
        )
        val kids = Profile(2, "Kind", isKids = true)
        val adult = Profile(1, "Default")
        assertThat(ProfileFilter.visibleCategories(cats, kids).map { it.id }).containsExactly(1L)
        assertThat(ProfileFilter.visibleCategories(cats, adult)).hasSize(2)
        assertThat(ProfileFilter.visibleCategories(cats, null)).hasSize(2)
        assertThat(ProfileFilter.hiddenCategoryIds(setOf(2L), kids)).containsExactly(2L)
        assertThat(ProfileFilter.hiddenCategoryIds(setOf(2L), adult)).isEmpty()
        assertThat(ProfileFilter.switchRequiresPin(kids, adult)).isTrue()
        assertThat(ProfileFilter.switchRequiresPin(adult, kids)).isFalse()
        assertThat(ProfileFilter.switchRequiresPin(kids, kids)).isFalse()
    }
}
