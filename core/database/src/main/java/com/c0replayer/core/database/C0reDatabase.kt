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
    ],
    version = 2,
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

        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2)

        fun build(context: Context): C0reDatabase =
            Room.databaseBuilder(context, C0reDatabase::class.java, NAME)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(*ALL_MIGRATIONS)
                .addCallback(FTS_CALLBACK)
                .build()

        fun inMemory(context: Context): C0reDatabase =
            Room.inMemoryDatabaseBuilder(context, C0reDatabase::class.java)
                .addCallback(FTS_CALLBACK)
                .allowMainThreadQueries()
                .build()
    }
}
