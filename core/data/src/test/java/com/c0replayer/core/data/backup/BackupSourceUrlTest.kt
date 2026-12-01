package com.c0replayer.core.data.backup

import com.c0replayer.core.data.DataTestSupport
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.SourceConfig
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

/** Backup (Audit CP-01): Voll-URLs nur im Payload; Restore verlagert sie ins SecureStorage und bereinigt Room. */
@RunWith(RobolectricTestRunner::class)
class BackupSourceUrlTest {
    private lateinit var db: C0reDatabase
    private val password = "backup-passwort".toCharArray()
    private val fullUrl = "https://host.example.invalid/get.php?username=alice&password=s3cret&type=m3u_plus"

    @Before
    fun setUp() {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
    }

    @After
    fun tearDown() = db.close()

    private class NoStore : RestoreSnapshotStore {
        var bytes: ByteArray? = null
        override suspend fun save(bytes: ByteArray) { this.bytes = bytes }
        override suspend fun load(): ByteArray? = bytes
        override suspend fun clear() { bytes = null }
    }

    @Test
    fun exportContainsFullUrlAndRestoreCleansRoom() = runTest {
        val secure = SecureStorage(DataTestSupport.secureStore(backgroundScope))
        val prefs = UserPreferencesRepository(DataTestSupport.preferencesStore(backgroundScope))
        val resync = object : SourceResync { override suspend fun resync(sourceId: Long) = true }
        val manager = BackupManager(db.backupDao(), secure, prefs, resync, NoStore()) { 1_700_000_000_000L }
        val repo = SourceRepository(db.sourceDao())
        val secrets = com.c0replayer.core.data.source.SourceSecrets(repo, secure)
        secrets.add(SourceConfig(name = "Geheim", type = SourceType.M3U, url = fullUrl))
        assertThat(repo.allOnce().single().url).doesNotContain("s3cret")

        val payload = manager.decode(manager.export(password), password)
        assertThat(payload.sources.single().config.url).isEqualTo(fullUrl)

        manager.restore(payload, resyncSources = false)

        val restored = repo.allOnce().single()
        assertThat(restored.url).doesNotContain("s3cret")
        assertThat(secrets.fullUrl(restored)).isEqualTo(fullUrl)
        assertThat(db.sourceDao().observeAll().first().single().url).doesNotContain("alice")
    }
}
