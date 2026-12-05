package com.c0replayer.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.c0replayer.core.database.dao.CategoryDao
import com.c0replayer.core.database.dao.ChannelDao
import com.c0replayer.core.database.dao.DownloadDao
import com.c0replayer.core.database.dao.EpgDao
import com.c0replayer.core.database.dao.FavoriteDao
import com.c0replayer.core.database.dao.BackupDao
import com.c0replayer.core.database.dao.ProfileDao
import com.c0replayer.core.database.dao.ReminderDao
import com.c0replayer.core.database.dao.SearchDao
import com.c0replayer.core.database.dao.SourceDao
import com.c0replayer.core.database.dao.VodDao
import com.c0replayer.core.database.dao.WatchProgressDao
import com.c0replayer.core.database.entity.CategoryEntity
import com.c0replayer.core.database.entity.ChannelEntity
import com.c0replayer.core.database.entity.DownloadEntity
import com.c0replayer.core.database.entity.EpgProgramEntity
import com.c0replayer.core.database.entity.FavoriteEntity
import com.c0replayer.core.database.entity.EpisodeEntity
import com.c0replayer.core.database.entity.ProfileEntity
import com.c0replayer.core.database.entity.ReminderEntity
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.database.entity.WatchProgressEntity
import com.c0replayer.core.database.fts.FtsSchema
import com.c0replayer.core.database.fts.install

@Database(
    entities = [
        SourceEntity::class,
        CategoryEntity::class,
        ChannelEntity::class,
        EpgProgramEntity::class,
        VodItemEntity::class,
        EpisodeEntity::class,
        WatchProgressEntity::class,
        ReminderEntity::class,
        DownloadEntity::class,
        ProfileEntity::class,
        FavoriteEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
abstract class C0reDatabase : RoomDatabase() {
    abstract fun sourceDao(): SourceDao
    abstract fun categoryDao(): CategoryDao
    abstract fun channelDao(): ChannelDao
    abstract fun epgDao(): EpgDao
    abstract fun vodDao(): VodDao
    abstract fun watchProgressDao(): WatchProgressDao
    abstract fun reminderDao(): ReminderDao
    abstract fun downloadDao(): DownloadDao
    abstract fun searchDao(): SearchDao
    abstract fun profileDao(): ProfileDao
    abstract fun backupDao(): BackupDao
    abstract fun favoriteDao(): FavoriteDao

    companion object {
        const val NAME = "c0re.db"

        /** Legt FTS-Tabellen + Trigger an. Idempotent, läuft bei jedem Öffnen (Absicherung nach Restore). */
        val FTS_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                FtsSchema.install(db)
            }

            override fun onOpen(db: SupportSQLiteDatabase) {
                FtsSchema.install(db)
            }
        }

        /** v2: externe IDs (IMDb/TMDb) für Filme, Serien und Episoden (Trakt-Scrobbling). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vod_items ADD COLUMN imdbId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE vod_items ADD COLUMN tmdbId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE episodes ADD COLUMN imdbId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE episodes ADD COLUMN tmdbId INTEGER DEFAULT NULL")
            }
        }

        /** v3: Profile (Standardprofil id=1) und profileId am Wiedergabefortschritt. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `profiles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `isKids` INTEGER NOT NULL DEFAULT 0)",
                )
                db.execSQL("INSERT OR IGNORE INTO profiles (id, name, isKids) VALUES (1, 'Default', 0)")
                db.execSQL("ALTER TABLE watch_progress ADD COLUMN profileId INTEGER NOT NULL DEFAULT 1")
            }
        }

        /** v4: Wiedergabefortschritt pro Profil, Primaerschluessel (profileId, contentKey). */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `watch_progress_new` (`contentKey` TEXT NOT NULL, `type` TEXT NOT NULL, " +
                        "`itemId` INTEGER NOT NULL, `title` TEXT NOT NULL, `posterUrl` TEXT, `streamUrl` TEXT NOT NULL, " +
                        "`positionMs` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                        "`completed` INTEGER NOT NULL, `profileId` INTEGER NOT NULL DEFAULT 1, " +
                        "PRIMARY KEY(`profileId`, `contentKey`))",
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO watch_progress_new (contentKey, type, itemId, title, posterUrl, streamUrl, " +
                        "positionMs, durationMs, updatedAt, completed, profileId) " +
                        "SELECT contentKey, type, itemId, title, posterUrl, streamUrl, positionMs, durationMs, updatedAt, " +
                        "completed, profileId FROM watch_progress",
                )
                db.execSQL("DROP TABLE watch_progress")
                db.execSQL("ALTER TABLE watch_progress_new RENAME TO watch_progress")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_progress_profileId_completed_updatedAt` " +
                        "ON `watch_progress` (`profileId`, `completed`, `updatedAt`)",
                )
            }
        }

        /**
         * v5: Favoriten pro Profil. Bisherige globale Favoriten (`channels.isFavorite`) gehen ins Standardprofil 1;
         * die alten Spalten bleiben (ungenutzt) bestehen, damit FTS-Trigger/Tabelle unangetastet bleiben.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `favorites` (`profileId` INTEGER NOT NULL, `channelId` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, PRIMARY KEY(`profileId`, `channelId`), " +
                        "FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`channelId`) REFERENCES `channels`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_favorites_channelId` ON `favorites` (`channelId`)")
                db.execSQL("INSERT OR IGNORE INTO profiles (id, name, isKids) VALUES (1, 'Default', 0)")
                db.execSQL(
                    "INSERT OR IGNORE INTO favorites (profileId, channelId, sortOrder) " +
                        "SELECT 1, id, favoriteOrder FROM channels WHERE isFavorite = 1",
                )
                db.execSQL("UPDATE channels SET isFavorite = 0, favoriteOrder = 0 WHERE isFavorite = 1")
            }
        }

        /**
         * v6 (Audit CP-01): keine Zugangsdaten/Tokens mehr in Room. Stream-/Bild-URLs von Xtream, Plex, Jellyfin und
         * Emby werden in `c0re://source/...`-Platzhalter umgeschrieben (channels, vod_items, episodes,
         * watch_progress, downloads). Schema unverändert; IDs/contentKeys bleiben stabil.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                CredentialUrlMigration.run(db)
            }
        }

        /** v7: pro Kanal/VOD-Eintrag optionale Header (`userAgent`, `referrer`) aus der M3U-Playlist. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (table in listOf("channels", "vod_items")) {
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `userAgent` TEXT DEFAULT NULL")
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `referrer` TEXT DEFAULT NULL")
                }
            }
        }

        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)

        /** Stellt das Standardprofil sicher (Neuinstallation legt Tabellen ohne Migration an). Idempotent. */
        val PROFILE_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) = ensureDefaultProfile(db)
            override fun onOpen(db: SupportSQLiteDatabase) = ensureDefaultProfile(db)
        }

        private fun ensureDefaultProfile(db: SupportSQLiteDatabase) {
            db.execSQL("INSERT OR IGNORE INTO profiles (id, name, isKids) VALUES (1, 'Default', 0)")
        }

        fun build(context: Context): C0reDatabase =
            Room.databaseBuilder(context, C0reDatabase::class.java, NAME)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(*ALL_MIGRATIONS)
                .addCallback(FTS_CALLBACK)
                .addCallback(PROFILE_CALLBACK)
                .build()

        fun inMemory(context: Context): C0reDatabase =
            Room.inMemoryDatabaseBuilder(context, C0reDatabase::class.java)
                .addCallback(FTS_CALLBACK)
                .addCallback(PROFILE_CALLBACK)
                .allowMainThreadQueries()
                .build()
    }
}
