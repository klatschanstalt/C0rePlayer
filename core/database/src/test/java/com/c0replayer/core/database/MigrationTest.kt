package com.c0replayer.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Prüft die Migration v1 → v2 (externe IMDb-/TMDb-IDs) gegen die exportierten Room-Schemata. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), C0reDatabase::class.java)

    @Test
    fun migrate1To2_addsExternalIdColumnsAndKeepsData() {
        helper.createDatabase(DB, 1).use { db ->
            db.execSQL(
                "INSERT INTO sources (id, name, type, url, epgOffsetMinutes, enabled, sortOrder, createdAt) " +
                    "VALUES (1, 'S', 'XTREAM', 'https://example.invalid', 0, 1, 0, 0)",
            )
            db.execSQL(
                "INSERT INTO vod_items (id, sourceId, remoteId, kind, title, addedAt, syncToken) " +
                    "VALUES (10, 1, 'r', 'MOVIE', 'Film', 0, 1)",
            )
        }

        helper.runMigrationsAndValidate(DB, 2, true, C0reDatabase.MIGRATION_1_2).use { db ->
            db.query("SELECT title, imdbId, tmdbId FROM vod_items WHERE id = 10").use { c ->
                assertThat(c.moveToFirst()).isTrue()
                assertThat(c.getString(0)).isEqualTo("Film")
                assertThat(c.isNull(1)).isTrue()
                assertThat(c.isNull(2)).isTrue()
            }
            db.execSQL("UPDATE episodes SET imdbId = 'tt1' WHERE 0") // Spalte existiert
        }
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
