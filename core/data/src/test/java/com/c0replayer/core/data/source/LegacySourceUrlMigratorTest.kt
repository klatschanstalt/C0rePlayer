package com.c0replayer.core.data.source

import com.c0replayer.core.data.DataTestSupport
import com.c0replayer.core.database.C0reDatabase
import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class LegacySourceUrlMigratorTest {
    private lateinit var db: C0reDatabase

    @Before
    fun setUp() {
        db = C0reDatabase.inMemory(RuntimeEnvironment.getApplication())
    }

    @After
    fun tearDown() = db.close()

    private val fullUrl = "https://host.example.invalid/get.php?username=alice&password=s3cret&type=m3u_plus"
    private val fullEpg = "https://host.example.invalid/xmltv.php?username=alice&password=s3cret"

    @Test
    fun migratesPlaintextUrlsIdempotentlyAndReadersGetFullUrl() = runTest {
        val repo = SourceRepository(db.sourceDao())
        val secure = SecureStorage(DataTestSupport.secureStore(backgroundScope))
        val plainId = repo.add(SourceConfig(name = "Plain", type = SourceType.M3U, url = "https://host.example.invalid/list.m3u"))
        val id = repo.add(SourceConfig(name = "Secret", type = SourceType.M3U, url = fullUrl, epgUrl = fullEpg))
        val migrator = LegacySourceUrlMigrator(repo, secure)

        assertThat(migrator.run()).isEqualTo(1)

        val stored = repo.get(id)!!
        assertThat(stored.url).doesNotContain("s3cret")
        assertThat(stored.url).doesNotContain("alice")
        assertThat(stored.epgUrl.orEmpty()).doesNotContain("s3cret")
        assertThat(repo.get(plainId)!!.url).isEqualTo("https://host.example.invalid/list.m3u")
        val full = SourceSecrets(repo, secure).get(id)!!
        assertThat(full.url).isEqualTo(fullUrl)
        assertThat(full.epgUrl).isEqualTo(fullEpg)

        // Zweiter Lauf: nichts mehr zu tun, Voll-URLs bleiben erhalten.
        assertThat(migrator.run()).isEqualTo(0)
        assertThat(SourceSecrets(repo, secure).fullUrl(repo.get(id)!!)).isEqualTo(fullUrl)
    }

    @Test
    fun addStoresOnlyDisplayUrlInRoom() = runTest {
        val repo = SourceRepository(db.sourceDao())
        val secure = SecureStorage(DataTestSupport.secureStore(backgroundScope))
        val secrets = SourceSecrets(repo, secure)

        val id = secrets.add(SourceConfig(name = "Neu", type = SourceType.M3U, url = fullUrl))

        assertThat(repo.get(id)!!.url).doesNotContain("s3cret")
        assertThat(secrets.fullUrl(repo.get(id)!!)).isEqualTo(fullUrl)
        secure.setCredentials(id, null) // Loeschen der Quelle entfernt auch die Voll-URL
        assertThat(secure.sourceUrls(id)).isNull()
    }
}
