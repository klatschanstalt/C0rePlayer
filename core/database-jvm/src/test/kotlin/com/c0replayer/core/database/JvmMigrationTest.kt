package com.c0replayer.core.database

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.model.SourceType
import com.google.common.truth.Truth.assertThat
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** Bestehende Desktop-Datenbanken (v6) müssen beim Update auf v7 erhalten bleiben (erste Desktop-Migration). */
class JvmMigrationTest {
    private fun source(name: String) = SourceEntity(
        name = name, type = SourceType.M3U, url = "https://example.invalid/list", username = null,
        epgUrl = null, userAgent = null, epgOffsetMinutes = 0, enabled = true, sortOrder = 0,
        lastSyncedAt = null, createdAt = 0,
    )

    @Test
    fun migrate6To7_keepsDataAndAddsHeaderColumns() = runBlocking<Unit> {
        val file = Files.createTempDirectory("c0re-mig").resolve("c0re.db").toFile()
        C0reDatabase.open(file).apply { sourceDao().insert(source("Bestand")); close() }

        // Datei auf den Stand v6 zurücksetzen: neue Spalten entfernen, Schema-Version 6.
        BundledSQLiteDriver().open(file.absolutePath).apply {
            for (table in listOf("channels", "vod_items")) {
                execSQL("ALTER TABLE `$table` DROP COLUMN `userAgent`")
                execSQL("ALTER TABLE `$table` DROP COLUMN `referrer`")
            }
            execSQL("PRAGMA user_version = 6")
            close()
        }

        C0reDatabase.open(file).apply { sourceDao().insert(source("Neu")); close() }

        BundledSQLiteDriver().open(file.absolutePath).apply {
            prepare("PRAGMA user_version").use { it.step(); assertThat(it.getLong(0)).isEqualTo(7) }
            prepare("SELECT COUNT(*) FROM sources").use { it.step(); assertThat(it.getLong(0)).isEqualTo(2) }
            prepare("SELECT userAgent, referrer FROM channels").use { it.step() }
            prepare("SELECT userAgent, referrer FROM vod_items").use { it.step() }
            close()
        }
        file.parentFile.deleteRecursively()
    }
}
