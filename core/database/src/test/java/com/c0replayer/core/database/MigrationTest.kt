package com.c0replayer.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Prüft die Migrationen v1 → v2 (externe IMDb-/TMDb-IDs) v2 → v3 (Profile) und v3 → v4 (Fortschritt pro Profil) gegen die exportierten Room-Schemata. */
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

    @Test
    fun migrate2To3_createsDefaultProfileAndKeepsProgress() {
        helper.createDatabase(DB, 2).use { db ->
            db.execSQL(
                "INSERT INTO watch_progress (contentKey, type, itemId, title, streamUrl, positionMs, durationMs, updatedAt, completed) " +
                    "VALUES ('MOVIE:1', 'MOVIE', 1, 'Film', 'https://example.invalid/a', 5000, 10000, 42, 0)",
            )
        }

        helper.runMigrationsAndValidate(DB, 3, true, C0reDatabase.MIGRATION_2_3).use { db ->
            db.query("SELECT id, name, isKids FROM profiles").use { c ->
                assertThat(c.count).isEqualTo(1)
                c.moveToFirst()
                assertThat(c.getLong(0)).isEqualTo(1L)
                assertThat(c.getInt(2)).isEqualTo(0)
            }
            db.query("SELECT title, positionMs, profileId FROM watch_progress WHERE contentKey = 'MOVIE:1'").use { c ->
                assertThat(c.moveToFirst()).isTrue()
                assertThat(c.getString(0)).isEqualTo("Film")
                assertThat(c.getLong(1)).isEqualTo(5000L)
                assertThat(c.getLong(2)).isEqualTo(1L)
            }
        }
    }

    @Test
    fun migrate3To4_keepsProgressAndAllowsSameKeyPerProfile() {
        helper.createDatabase(DB, 3).use { db ->
            db.execSQL("INSERT INTO profiles (id, name, isKids) VALUES (2, 'Kid', 1)")
            db.execSQL(
                "INSERT INTO watch_progress (contentKey, type, itemId, title, streamUrl, positionMs, durationMs, updatedAt, completed, profileId) " +
                    "VALUES ('MOVIE:1', 'MOVIE', 1, 'Film', 'https://example.invalid/a', 5000, 10000, 42, 0, 2)",
            )
        }

        helper.runMigrationsAndValidate(DB, 4, true, C0reDatabase.MIGRATION_3_4).use { db ->
            db.query("SELECT title, positionMs, profileId FROM watch_progress WHERE contentKey = 'MOVIE:1'").use { c ->
                assertThat(c.count).isEqualTo(1)
                c.moveToFirst()
                assertThat(c.getString(0)).isEqualTo("Film")
                assertThat(c.getLong(1)).isEqualTo(5000L)
                assertThat(c.getLong(2)).isEqualTo(2L)
            }
            db.execSQL(
                "INSERT INTO watch_progress (contentKey, type, itemId, title, streamUrl, positionMs, durationMs, updatedAt, completed, profileId) " +
                    "VALUES ('MOVIE:1', 'MOVIE', 1, 'Film', 'https://example.invalid/a', 100, 10000, 43, 0, 1)",
            )
            db.query("SELECT COUNT(*) FROM watch_progress").use { c ->
                c.moveToFirst()
                assertThat(c.getInt(0)).isEqualTo(2)
            }
        }
    }

    @Test
    fun migrate4To5_movesGlobalFavoritesToDefaultProfile() {
        helper.createDatabase(DB, 4).use { db ->
            db.execSQL(
                "INSERT INTO sources (id, name, type, url, epgOffsetMinutes, enabled, sortOrder, createdAt) " +
                    "VALUES (1, 'S', 'M3U', 'https://example.invalid', 0, 1, 0, 0)",
            )
            db.execSQL("INSERT INTO profiles (id, name, isKids) VALUES (1, 'Default', 0)")
            for ((id, fav, order) in listOf(Triple(10, 1, 2), Triple(11, 0, 0), Triple(12, 1, 0))) {
                db.execSQL(
                    "INSERT INTO channels (id, sourceId, categoryId, remoteId, name, streamUrl, catchupType, catchupDays, " +
                        "sortOrder, syncToken, isFavorite, favoriteOrder, isHidden) " +
                        "VALUES ($id, 1, 0, 'r$id', 'C$id', 'https://example.invalid/$id', 'NONE', 0, 0, 1, $fav, $order, 0)",
                )
            }
        }

        helper.runMigrationsAndValidate(DB, 5, true, C0reDatabase.MIGRATION_4_5).use { db ->
            db.query("SELECT channelId, sortOrder FROM favorites WHERE profileId = 1 ORDER BY sortOrder, channelId").use { c ->
                assertThat(c.count).isEqualTo(2)
                c.moveToFirst()
                assertThat(c.getLong(0)).isEqualTo(12L)
                c.moveToNext()
                assertThat(c.getLong(0)).isEqualTo(10L)
                assertThat(c.getInt(1)).isEqualTo(2)
            }
            db.query("SELECT COUNT(*) FROM channels").use { c ->
                c.moveToFirst()
                assertThat(c.getInt(0)).isEqualTo(3)
            }
        }
    }

    @Test
    fun migrateAll_from1To5() {
        helper.createDatabase(DB, 1).close()
        helper.runMigrationsAndValidate(DB, 5, true, *C0reDatabase.ALL_MIGRATIONS).close()
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
