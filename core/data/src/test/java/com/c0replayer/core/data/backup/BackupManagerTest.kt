package com.c0replayer.core.data.backup

import com.c0replayer.core.data.DataTestSupport
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.entity.CategoryImport
import com.c0replayer.core.database.entity.ChannelImport
import com.c0replayer.core.database.entity.ProfileEntity
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.ThemeMode
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import com.c0replayer.core.database.entity.FavoriteEntity
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BackupManagerTest {
    private lateinit var db: C0reDatabase
    private val password = "backup-passwort".toCharArray()

    @Before
    fun setUp() {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
    }

    @After
    fun tearDown() = db.close()

    private inline fun <reified T : Throwable> expectFail(block: () -> Unit) {
        val error = runCatching { block() }.exceptionOrNull()
        assertThat(error).isInstanceOf(T::class.java)
    }

    private class FakeSnapshotStore : RestoreSnapshotStore {
        var bytes: ByteArray? = null
        override suspend fun save(bytes: ByteArray) { this.bytes = bytes }
        override suspend fun load(): ByteArray? = bytes
        override suspend fun clear() { bytes = null }
    }

    private class Env(
        val manager: BackupManager,
        val secure: SecureStorage,
        val prefs: UserPreferencesRepository,
        val store: FakeSnapshotStore,
    )

    private suspend fun addSecondSource() = db.sourceDao().insert(
        SourceEntity(
            name = "Zweit", type = SourceType.M3U, url = "https://zwei.example.invalid/list.m3u", username = null, epgUrl = null,
            userAgent = null, epgOffsetMinutes = 0, enabled = true, sortOrder = 1, lastSyncedAt = null, createdAt = 2,
        ),
    )

    private suspend fun sourceNames() = db.sourceDao().observeAll().first().map { it.name }

    private fun TestScope.env(resyncFailing: Boolean = false): Env {
        val secure = SecureStorage(DataTestSupport.secureStore(backgroundScope))
        val prefs = UserPreferencesRepository(DataTestSupport.preferencesStore(backgroundScope))
        val resync = object : SourceResync {
            // Simuliert den Sync: legt Kategorie und Sender neu an (Kaskade hat die alten gelöscht).
            override suspend fun resync(sourceId: Long): Boolean {
                if (resyncFailing) return false
                db.categoryDao().upsertImports(listOf(CategoryImport(sourceId * 100, sourceId, "cat-news", "News", ContentKind.LIVE, 0, 1)))
                db.channelDao().upsertImports(
                    listOf(
                        ChannelImport(
                            id = sourceId * 1000, sourceId = sourceId, categoryId = sourceId * 100, remoteId = "ch1", name = "Eins",
                            number = null, logoUrl = null, streamUrl = "https://s.example.invalid/1", epgChannelId = null,
                            groupTitle = null, catchupType = CatchupType.NONE, catchupDays = 0, catchupSource = null,
                            sortOrder = 0, syncToken = 1,
                        ),
                    ),
                )
                return true
            }
        }
        val store = FakeSnapshotStore()
        return Env(BackupManager(db.backupDao(), secure, prefs, resync, store) { 1_700_000_000_000L }, secure, prefs, store)
    }

    private suspend fun seed(env: Env): Long {
        val id = db.sourceDao().insert(
            SourceEntity(
                name = "Meine Quelle", type = SourceType.XTREAM, url = "https://example.invalid", username = "u", epgUrl = null,
                userAgent = null, epgOffsetMinutes = 30, enabled = true, sortOrder = 0, lastSyncedAt = 5, createdAt = 1,
            ),
        )
        env.secure.setCredentials(id, SourceCredentials(password = "geheim-123"))
        db.categoryDao().upsertImports(listOf(CategoryImport(77, id, "cat-news", "News", ContentKind.LIVE, 0, 1)))
        db.categoryDao().rename(77, "Nachrichten")
        db.categoryDao().setLocked(77, true)
        db.channelDao().upsertImports(
            listOf(
                ChannelImport(
                    id = 88, sourceId = id, categoryId = 77, remoteId = "ch1", name = "Eins", number = null, logoUrl = null,
                    streamUrl = "https://s.example.invalid/1", epgChannelId = null, groupTitle = null, catchupType = CatchupType.NONE,
                    catchupDays = 0, catchupSource = null, sortOrder = 0, syncToken = 1,
                ),
            ),
        )
        db.profileDao().insert(ProfileEntity(name = "Kind", isKids = true))
        db.favoriteDao().insert(FavoriteEntity(profileId = 1, channelId = 88, sortOrder = 3))
        db.favoriteDao().insert(FavoriteEntity(profileId = 2, channelId = 88, sortOrder = 7))
        env.prefs.update { it.copy(themeMode = ThemeMode.DARK, expertMode = true) }
        env.prefs.updatePlayer { it.copy(audioDelayMs = 250) }
        return id
    }

    @Test
    fun legacyPayload_favoritesBelongToDefaultProfile() {
        val legacy = BackupPayload(channels = listOf(BackupChannel(1, "a", isFavorite = true, favoriteOrder = 2), BackupChannel(1, "b", isHidden = true)))
        assertThat(legacy.effectiveFavorites()).containsExactly(BackupFavorite(1, "a", 1, 2))
        val current = legacy.copy(favorites = listOf(BackupFavorite(1, "b", 2, 0)))
        assertThat(current.effectiveFavorites()).containsExactly(BackupFavorite(1, "b", 2, 0))
    }

    @Test
    fun exportImport_roundTripRestoresEverything() = runTest {
        val env = env()
        seed(env)
        val file = env.manager.export(password)
        assertThat(file.decodeToString()).doesNotContain("geheim-123")
        assertThat(file.decodeToString()).doesNotContain("example.invalid")

        // Zustand verändern, dann Backup einspielen.
        env.prefs.update { it.copy(themeMode = ThemeMode.LIGHT, expertMode = false) }
        db.profileDao().insert(ProfileEntity(name = "Extra"))

        val payload = env.manager.decode(file, password)
        assertThat(env.manager.summarize(payload).sources).isEqualTo(1)
        val summary = env.manager.restore(payload)
        assertThat(summary.failedSyncs).isEqualTo(0)

        val sources = db.sourceDao().observeAll().first()
        assertThat(sources).hasSize(1)
        val restored = sources.single()
        assertThat(restored.name).isEqualTo("Meine Quelle")
        assertThat(restored.lastSyncedAt).isNull()
        assertThat(env.secure.credentials(restored.id)?.password).isEqualTo("geheim-123")

        val category = db.categoryDao().getById(restored.id * 100)!!
        assertThat(category.customName).isEqualTo("Nachrichten")
        assertThat(category.isLocked).isTrue()
        val channel = db.channelDao().getById(restored.id * 1000)!!
        assertThat(channel.name).isEqualTo("Eins")
        val kindId = db.profileDao().getAll().first { it.name == "Kind" }.id
        val fav1 = db.favoriteDao().observeIds(1).first()
        assertThat(fav1).containsExactly(restored.id * 1000)
        assertThat(db.favoriteDao().observeIds(kindId).first()).containsExactly(restored.id * 1000)

        assertThat(db.profileDao().getAll().map { it.name }).containsExactly("Default", "Kind")
        val prefs = env.prefs.preferences.first()
        assertThat(prefs.themeMode).isEqualTo(ThemeMode.DARK)
        assertThat(prefs.expertMode).isTrue()
        assertThat(prefs.player.audioDelayMs).isEqualTo(250)
    }

    @Test
    fun restore_dropsOldSourceCredentials() = runTest {
        val env = env()
        val oldId = seed(env)
        val payload = env.manager.decode(env.manager.export(password), password)
        env.manager.restore(payload, resyncSources = false)
        assertThat(env.secure.credentials(oldId)?.password).isNull() // alte ID (autoincrement) wird nicht wiederverwendet
        assertThat(db.categoryDao().getById(77)).isNull() // Kaskade hat Altbestand entfernt
    }

    @Test
    fun failedResync_isReported() = runTest {
        val env = env(resyncFailing = true)
        seed(env)
        val payload = env.manager.decode(env.manager.export(password), password)
        assertThat(env.manager.restore(payload).failedSyncs).isEqualTo(1)
    }

    @Test
    fun wrongPassword_failsWithoutTouchingData() = runTest {
        val env = env()
        seed(env)
        val file = env.manager.export(password)
        expectFail<BackupException.WrongPasswordOrCorrupt> { env.manager.decode(file, "falsch".toCharArray()) }
        assertThat(db.sourceDao().observeAll().first()).hasSize(1)
    }

    @Test
    fun tamperedFile_isRejected() = runTest {
        val env = env()
        seed(env)
        val file = env.manager.export(password)
        file[file.size / 2] = (file[file.size / 2] + 1).toByte()
        expectFail<BackupException.WrongPasswordOrCorrupt> { env.manager.decode(file, password) }
    }

    @Test
    fun notABackup_isInvalidFormat() = runTest {
        val env = env()
        expectFail<BackupException.InvalidFormat> { env.manager.decode("kein backup, nur text".repeat(5).encodeToByteArray(), password) }
    }

    @Test
    fun failureAfterRoomStep_rollsBackToSnapshot() = runTest {
        val env = env()
        seed(env)
        val payload = env.manager.decode(env.manager.export(password), password)
        addSecondSource()
        env.prefs.update { it.copy(themeMode = ThemeMode.LIGHT) }
        env.manager.afterRoomStep = { error("boom") }

        val outcome = env.manager.restoreCatching(payload)
        assertThat(outcome).isInstanceOf(RestoreOutcome.Failed::class.java)
        assertThat((outcome as RestoreOutcome.Failed).rolledBack).isTrue()
        assertThat(sourceNames()).containsExactly("Meine Quelle", "Zweit")
        val first = db.sourceDao().observeAll().first().first { it.name == "Meine Quelle" }
        assertThat(env.secure.credentials(first.id)?.password).isEqualTo("geheim-123")
        val prefs = env.prefs.preferences.first()
        assertThat(prefs.themeMode).isEqualTo(ThemeMode.LIGHT)
        assertThat(prefs.restoreInProgress).isFalse()
        assertThat(env.store.bytes).isNull()
    }

    @Test
    fun processDeathMidRestore_isRecoveredOnStart() = runTest {
        val env = env()
        seed(env)
        val payload = env.manager.decode(env.manager.export(password), password)
        addSecondSource()
        env.manager.afterRoomStep = { error("process died") }
        env.manager.rollbackOnFailure = false
        expectFail<IllegalStateException> { env.manager.restore(payload) }
        // Zwischenzustand: Marker gesetzt, Snapshot vorhanden, Room bereits ersetzt.
        assertThat(env.prefs.preferences.first().restoreInProgress).isTrue()
        assertThat(env.store.bytes).isNotNull()
        assertThat(sourceNames()).containsExactly("Meine Quelle")

        assertThat(env.manager.recoverIfInterrupted()).isTrue()
        assertThat(sourceNames()).containsExactly("Meine Quelle", "Zweit")
        assertThat(env.prefs.preferences.first().restoreInProgress).isFalse()
        assertThat(env.store.bytes).isNull()
        assertThat(env.manager.recoverIfInterrupted()).isFalse()
    }

    @Test
    fun successfulRestore_clearsMarkerAndSnapshot() = runTest {
        val env = env()
        seed(env)
        val payload = env.manager.decode(env.manager.export(password), password)
        val outcome = env.manager.restoreCatching(payload)
        assertThat(outcome).isInstanceOf(RestoreOutcome.Success::class.java)
        assertThat(env.prefs.preferences.first().restoreInProgress).isFalse()
        assertThat(env.store.bytes).isNull()
    }
}
