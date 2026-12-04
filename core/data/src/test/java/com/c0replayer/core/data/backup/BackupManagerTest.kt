package com.c0replayer.core.data.backup

import com.c0replayer.core.data.DataTestSupport
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.entity.CategoryImport
import com.c0replayer.core.database.entity.ChannelImport
import com.c0replayer.core.database.entity.EpisodeEntity
import com.c0replayer.core.database.entity.ProfileEntity
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.database.entity.WatchProgressEntity
import com.c0replayer.core.datastore.TraktTokens
import com.c0replayer.core.datastore.crypto.PinHash
import com.c0replayer.core.model.ProgressType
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
                db.vodDao().upsertAll(
                    listOf(
                        vod(sourceId * 5000, sourceId, "m1", ContentKind.MOVIE),
                        vod(sourceId * 6000, sourceId, "s1", ContentKind.SERIES),
                    ),
                )
                return true
            }

            // Simuliert das Nachladen der Episoden einer Serie.
            override suspend fun loadEpisodes(seriesId: Long): Boolean {
                val series = db.vodDao().getById(seriesId) ?: return false
                db.vodDao().upsertEpisodes(
                    listOf(
                        EpisodeEntity(
                            id = series.sourceId * 7000, seriesId = seriesId, sourceId = series.sourceId, remoteId = "e1", season = 1,
                            episode = 1, title = "Folge", plot = null, streamUrl = "c0re://source/${series.sourceId}/series/e1.mp4",
                            durationSec = null, thumbnailUrl = null,
                        ),
                    ),
                )
                return true
            }
        }
        val store = FakeSnapshotStore()
        return Env(BackupManager(db.backupDao(), secure, prefs, resync, store) { 1_700_000_000_000L }, secure, prefs, store)
    }

    private fun vod(id: Long, sourceId: Long, remoteId: String, kind: ContentKind) = VodItemEntity(
        id = id, sourceId = sourceId, categoryId = null, remoteId = remoteId, kind = kind, title = remoteId, plot = null,
        posterUrl = null, backdropUrl = null, year = null, rating = null, genre = null, durationSec = null, streamUrl = null,
        containerExtension = null, addedAt = 0, syncToken = 1,
    )

    private fun progress(type: ProgressType, itemId: Long, url: String, profileId: Long = 1, pos: Long = 1000) = WatchProgressEntity(
        contentKey = com.c0replayer.core.model.WatchProgress.keyFor(type, itemId), type = type, itemId = itemId, title = "T$itemId",
        posterUrl = null, streamUrl = url, positionMs = pos, durationMs = 10_000, updatedAt = 42, completed = false, profileId = profileId,
    )

    /** Film 500, Serie 600 mit Episode 700 sowie Sender 88 samt Fortschritt (plus Catch-up, der entfallen soll). */
    private suspend fun seedProgress(id: Long) {
        db.vodDao().upsertAll(listOf(vod(500, id, "m1", ContentKind.MOVIE), vod(600, id, "s1", ContentKind.SERIES)))
        db.vodDao().upsertEpisodes(
            listOf(
                EpisodeEntity(
                    id = 700, seriesId = 600, sourceId = id, remoteId = "e1", season = 1, episode = 1, title = "Folge", plot = null,
                    streamUrl = "c0re://source/$id/series/e1.mp4", durationSec = null, thumbnailUrl = null,
                ),
            ),
        )
        val dao = db.watchProgressDao()
        dao.upsert(progress(ProgressType.MOVIE, 500, "c0re://source/$id/movie/m1.mp4", pos = 3000))
        dao.upsert(progress(ProgressType.EPISODE, 700, "c0re://source/$id/series/e1.mp4"))
        dao.upsert(progress(ProgressType.LIVE, 88, "c0re://source/$id/live/ch1.ts"))
        dao.upsert(progress(ProgressType.CATCHUP, 999, "c0re://source/$id/live/x"))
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

    private suspend fun seedSecrets(env: Env) {
        env.secure.setParentalPinHash(PinHash("salt-x", "hash-x", 1000))
        env.secure.setOpenSubtitles("os-key", "os-user", "os-pass")
        env.secure.setTraktClient("trakt-id", "trakt-secret")
        env.secure.setTraktTokens(TraktTokens("acc-tok", "ref-tok", 99))
    }

    @Test
    fun secrets_roundTripThroughEncryptedBackup() = runTest {
        val env = env()
        seed(env)
        seedSecrets(env)
        val file = env.manager.export(password)
        val text = file.decodeToString()
        assertThat(text).doesNotContain("hash-x")
        assertThat(text).doesNotContain("os-pass")
        assertThat(text).doesNotContain("ref-tok")

        env.secure.wipe()
        val payload = env.manager.decode(file, password)
        val summary = env.manager.summarize(payload)
        assertThat(summary.hasParentalPin).isTrue()
        assertThat(summary.hasOpenSubtitles).isTrue()
        assertThat(summary.hasTrakt).isTrue()
        assertThat(payload.toString()).doesNotContain("os-pass")
        env.manager.restore(payload, resyncSources = false)

        assertThat(env.secure.parentalPinHash()).isEqualTo(PinHash("salt-x", "hash-x", 1000))
        assertThat(env.secure.openSubtitlesConfig()).isEqualTo(Triple("os-key", "os-user", "os-pass"))
        assertThat(env.secure.traktClient()).isEqualTo("trakt-id" to "trakt-secret")
        assertThat(env.secure.traktTokens()).isEqualTo(TraktTokens("acc-tok", "ref-tok", 99))
    }

    @Test
    fun legacyPayload_keepsExistingSecrets() = runTest {
        val env = env()
        seed(env)
        seedSecrets(env)
        val legacy = BackupPayload(profiles = listOf(com.c0replayer.core.model.Profile(1, "Default")))
        assertThat(legacy.secretsIncluded).isFalse()
        env.manager.restore(legacy, resyncSources = false)
        assertThat(env.secure.parentalPinHash()).isEqualTo(PinHash("salt-x", "hash-x", 1000))
        assertThat(env.secure.openSubtitlesConfig().first).isEqualTo("os-key")
        assertThat(env.secure.traktTokens()).isEqualTo(TraktTokens("acc-tok", "ref-tok", 99))
    }

    @Test
    fun backupWithoutSecrets_clearsLocalSecrets() = runTest {
        val env = env()
        seed(env)
        val file = env.manager.export(password)
        seedSecrets(env)
        env.manager.restore(env.manager.decode(file, password), resyncSources = false)
        assertThat(env.secure.parentalPinHash()).isNull()
        assertThat(env.secure.openSubtitlesConfig()).isEqualTo(Triple(null, null, null))
        assertThat(env.secure.traktClient()).isNull()
        assertThat(env.secure.traktTokens()).isNull()
    }

    @Test
    fun progress_isMappedToNewIdsAfterRestore() = runTest {
        val env = env()
        val oldId = seed(env)
        seedProgress(oldId)
        val payload = env.manager.decode(env.manager.export(password), password)
        // Catch-up entfaellt, drei portable Eintraege.
        assertThat(payload.watchProgress.map { it.type }).containsExactly("MOVIE", "EPISODE", "LIVE")
        assertThat(env.manager.summarize(payload).progress).isEqualTo(3)

        env.manager.restore(payload)
        val newId = db.sourceDao().observeAll().first().single().id
        val dao = db.watchProgressDao()
        val movie = dao.get(1, "movie:${newId * 5000}")!!
        assertThat(movie.positionMs).isEqualTo(3000)
        assertThat(movie.itemId).isEqualTo(newId * 5000)
        assertThat(movie.streamUrl).isEqualTo("c0re://source/$newId/movie/m1.mp4")
        val episode = dao.get(1, "episode:${newId * 7000}")!!
        assertThat(episode.type).isEqualTo(ProgressType.EPISODE)
        assertThat(dao.get(1, "live:${newId * 1000}")).isNotNull()
        // Alte Schluessel (alte IDs) und Catch-up sind weg.
        assertThat(dao.get(1, "movie:500")).isNull()
        assertThat(dao.get(1, "catchup:999")).isNull()
    }

    @Test
    fun progress_withoutResync_skipsUnresolvableEpisodes() = runTest {
        val env = env()
        val oldId = seed(env)
        seedProgress(oldId)
        val payload = env.manager.decode(env.manager.export(password), password)
        env.manager.restore(payload, resyncSources = false)
        val dao = db.backupDao()
        assertThat(dao.allProgress()).isEmpty() // ohne Sync gibt es keine Inhalte, denen Fortschritt zugeordnet werden koennte
    }

    @Test
    fun rollback_restoresSecretsAndProgress() = runTest {
        val env = env()
        val oldId = seed(env)
        seedSecrets(env)
        seedProgress(oldId)
        val payload = env.manager.decode(env.manager.export(password), password)
        // Payload mit anderen Geheimnissen, dann Fehler nach dem Room-Schritt.
        val changed = payload.copy(parentalPin = PinHash("other", "other", 1), openSubtitles = null, trakt = null)
        env.manager.afterRoomStep = { error("boom") }
        val outcome = env.manager.restoreCatching(changed)
        assertThat((outcome as RestoreOutcome.Failed).rolledBack).isTrue()
        assertThat(env.secure.parentalPinHash()).isEqualTo(PinHash("salt-x", "hash-x", 1000))
        assertThat(env.secure.openSubtitlesConfig().third).isEqualTo("os-pass")
        assertThat(env.secure.traktTokens()?.refreshToken).isEqualTo("ref-tok")
        val newId = db.sourceDao().observeAll().first().single().id
        assertThat(db.watchProgressDao().get(1, "movie:${newId * 5000}")).isNotNull()
        assertThat(db.watchProgressDao().get(1, "episode:${newId * 7000}")).isNotNull()
    }
}
