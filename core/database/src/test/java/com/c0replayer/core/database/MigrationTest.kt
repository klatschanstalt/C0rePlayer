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
    fun migrate5To6_replacesCredentialUrlsWithPlaceholdersAndKeepsKeys() {
        helper.createDatabase(DB, 5).use { db ->
            val sources = listOf(
                Triple(1, "XTREAM", "http://panel.example.invalid:8080"),
                Triple(2, "PLEX", "http://plex.example.invalid:32400"),
                Triple(3, "JELLYFIN", "https://jf.example.invalid"),
                Triple(4, "EMBY", "https://emby.example.invalid"),
                Triple(5, "M3U", "https://list.example.invalid/list.m3u"),
            )
            for ((id, type, url) in sources) {
                db.execSQL(
                    "INSERT INTO sources (id, name, type, url, epgOffsetMinutes, enabled, sortOrder, createdAt) " +
                        "VALUES ($id, 'S$id', '$type', '$url', 0, 1, 0, 0)",
                )
            }
            db.execSQL("INSERT OR IGNORE INTO profiles (id, name, isKids) VALUES (1, 'Default', 0)")
            fun channel(id: Int, sourceId: Int, url: String, logo: String?) = db.execSQL(
                "INSERT INTO channels (id, sourceId, categoryId, remoteId, name, logoUrl, streamUrl, catchupType, catchupDays, " +
                    "sortOrder, syncToken, isFavorite, favoriteOrder, isHidden) " +
                    "VALUES ($id, $sourceId, 0, 'r$id', 'C$id', ${logo?.let { "'$it'" } ?: "NULL"}, '$url', 'NONE', 0, 0, 1, 0, 0, 0)",
            )
            channel(10, 1, "http://panel.example.invalid:8080/live/user/s3cret/101.ts", "http://img.example.invalid/live/a/b/c.png")
            channel(11, 3, "https://jf.example.invalid/Videos/j1/stream?static=true&api_key=jf-token", "https://jf.example.invalid/Items/j1/Images/Primary?tag=t")
            channel(12, 5, "http://host.example.invalid/live/u/p/7.ts", null) // M3U: unverändert
            db.execSQL("INSERT INTO favorites (profileId, channelId, sortOrder) VALUES (1, 10, 0)")
            fun vod(id: Int, sourceId: Int, kind: String, url: String?, poster: String?) = db.execSQL(
                "INSERT INTO vod_items (id, sourceId, remoteId, kind, title, posterUrl, streamUrl, addedAt, syncToken) " +
                    "VALUES ($id, $sourceId, 'r$id', '$kind', 'V$id', ${poster?.let { "'$it'" } ?: "NULL"}, ${url?.let { "'$it'" } ?: "NULL"}, 0, 1)",
            )
            vod(20, 1, "MOVIE", "http://panel.example.invalid:8080/movie/user/s3cret/55.mkv", null)
            vod(21, 2, "MOVIE", "http://plex.example.invalid:32400/library/parts/5/1/file.mkv?X-Plex-Token=plex-token",
                "http://plex.example.invalid:32400/library/metadata/1/thumb/2?X-Plex-Token=plex-token")
            vod(22, 4, "MOVIE", "https://emby.example.invalid/Videos/e1/stream?static=true&api_key=emby-token", null)
            vod(23, 1, "SERIES", null, null)
            db.execSQL(
                "INSERT INTO episodes (id, seriesId, sourceId, remoteId, season, episode, title, streamUrl) " +
                    "VALUES (30, 23, 1, '802', 1, 2, 'E2', 'http://panel.example.invalid:8080/series/user/s3cret/802.mkv')",
            )
            db.execSQL(
                "INSERT INTO watch_progress (contentKey, type, itemId, title, streamUrl, positionMs, durationMs, updatedAt, completed, profileId) " +
                    "VALUES ('movie:20', 'MOVIE', 20, 'Film', 'http://panel.example.invalid:8080/movie/user/s3cret/55.mkv', 5000, 10000, 42, 0, 1)",
            )
            db.execSQL(
                "INSERT INTO watch_progress (contentKey, type, itemId, title, streamUrl, positionMs, durationMs, updatedAt, completed, profileId) " +
                    "VALUES ('episode:30', 'EPISODE', 30, 'E2', 'http://panel.example.invalid:8080/series/user/s3cret/802.mkv', 100, 10000, 43, 0, 1)",
            )
            db.execSQL(
                "INSERT INTO downloads (id, contentKey, title, uri, state, bytesDownloaded, totalBytes, createdAt) " +
                    "VALUES ('movie:21', 'movie:21', 'Plex-Film', " +
                    "'http://plex.example.invalid:32400/library/parts/5/1/file.mkv?X-Plex-Token=plex-token', 'COMPLETED', 10, 10, 1)",
            )
        }

        helper.runMigrationsAndValidate(DB, 6, true, C0reDatabase.MIGRATION_5_6).use { db ->
            fun scalar(sql: String): String? = db.query(sql).use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null }
            assertThat(scalar("SELECT streamUrl FROM channels WHERE id = 10")).isEqualTo("c0re://source/1/live/101.ts")
            // Logos von Drittanbietern bleiben, Jellyfin-Bilder ohne Token ebenfalls
            assertThat(scalar("SELECT logoUrl FROM channels WHERE id = 10")).isEqualTo("http://img.example.invalid/live/a/b/c.png")
            assertThat(scalar("SELECT streamUrl FROM channels WHERE id = 11")).isEqualTo("c0re://source/3/path/Videos/j1/stream?static=true")
            assertThat(scalar("SELECT logoUrl FROM channels WHERE id = 11")).isEqualTo("https://jf.example.invalid/Items/j1/Images/Primary?tag=t")
            assertThat(scalar("SELECT streamUrl FROM channels WHERE id = 12")).isEqualTo("http://host.example.invalid/live/u/p/7.ts")
            assertThat(scalar("SELECT streamUrl FROM vod_items WHERE id = 20")).isEqualTo("c0re://source/1/movie/55.mkv")
            assertThat(scalar("SELECT streamUrl FROM vod_items WHERE id = 21")).isEqualTo("c0re://source/2/path/library/parts/5/1/file.mkv")
            assertThat(scalar("SELECT posterUrl FROM vod_items WHERE id = 21")).isEqualTo("c0re://source/2/path/library/metadata/1/thumb/2")
            assertThat(scalar("SELECT streamUrl FROM vod_items WHERE id = 22")).isEqualTo("c0re://source/4/path/Videos/e1/stream?static=true")
            assertThat(scalar("SELECT streamUrl FROM vod_items WHERE id = 23")).isNull()
            assertThat(scalar("SELECT streamUrl FROM episodes WHERE id = 30")).isEqualTo("c0re://source/1/series/802.mkv")
            assertThat(scalar("SELECT streamUrl FROM watch_progress WHERE contentKey = 'movie:20'")).isEqualTo("c0re://source/1/movie/55.mkv")
            assertThat(scalar("SELECT streamUrl FROM watch_progress WHERE contentKey = 'episode:30'")).isEqualTo("c0re://source/1/series/802.mkv")
            assertThat(scalar("SELECT positionMs FROM watch_progress WHERE contentKey = 'movie:20'")).isEqualTo("5000")
            assertThat(scalar("SELECT uri FROM downloads WHERE id = 'movie:21'")).isEqualTo("c0re://source/2/path/library/parts/5/1/file.mkv")
            assertThat(scalar("SELECT contentKey FROM downloads WHERE id = 'movie:21'")).isEqualTo("movie:21")
            // Favoriten und IDs bleiben zuordenbar
            assertThat(scalar("SELECT channelId FROM favorites WHERE profileId = 1")).isEqualTo("10")
            // Nirgends bleiben Zugangsdaten zurück
            for (table in listOf("channels" to "streamUrl", "vod_items" to "streamUrl", "vod_items" to "posterUrl", "episodes" to "streamUrl", "watch_progress" to "streamUrl", "downloads" to "uri")) {
                for (secret in listOf("s3cret", "plex-token", "jf-token", "emby-token")) {
                    assertThat(scalar("SELECT COUNT(*) FROM ${table.first} WHERE ${table.second} LIKE '%$secret%'")).isEqualTo("0")
                }
            }
        }
    }

    @Test
    fun migrate6To7_addsPerEntryHeaderColumns() {
        helper.createDatabase(DB, 6).use { db ->
            db.execSQL("INSERT INTO sources (id, name, type, url, epgOffsetMinutes, enabled, sortOrder, createdAt) VALUES (1, 'M3U', 'M3U', 'http://x.invalid/l.m3u', 0, 1, 0, 1)")
            db.execSQL(
                "INSERT INTO channels (id, sourceId, remoteId, name, streamUrl, catchupType, catchupDays, sortOrder, syncToken) " +
                    "VALUES (10, 1, 'r', 'Kanal', 'http://x.invalid/a.ts', 'NONE', 0, 0, 1)",
            )
        }
        helper.runMigrationsAndValidate(DB, 7, true, C0reDatabase.MIGRATION_6_7).use { db ->
            db.query("SELECT name, userAgent, referrer FROM channels WHERE id = 10").use { c ->
                assertThat(c.moveToFirst()).isTrue()
                assertThat(c.getString(0)).isEqualTo("Kanal")
                assertThat(c.isNull(1)).isTrue()
                assertThat(c.isNull(2)).isTrue()
            }
            db.execSQL("UPDATE channels SET userAgent = 'VLC/3', referrer = 'http://r.invalid/' WHERE id = 10")
            db.query("SELECT userAgent FROM vod_items").use { assertThat(it.count).isEqualTo(0) }
        }
    }

    @Test
    fun migrateAll_from1To7() {
        helper.createDatabase(DB, 1).close()
        helper.runMigrationsAndValidate(DB, 7, true, *C0reDatabase.ALL_MIGRATIONS).close()
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
