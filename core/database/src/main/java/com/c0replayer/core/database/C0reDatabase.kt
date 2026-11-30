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
import com.c0replayer.core.database.entity.EpisodeEntity
import com.c0replayer.core.database.entity.ProfileEntity
import com.c0replayer.core.database.entity.ReminderEntity
import com.c0replayer.core.database.entity.SourceEntity
import com.c0replayer.core.database.entity.VodItemEntity
import com.c0replayer.core.database.entity.WatchProgressEntity
import com.c0replayer.core.database.fts.FtsSchema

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
    ],
    version = 3,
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

        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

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
