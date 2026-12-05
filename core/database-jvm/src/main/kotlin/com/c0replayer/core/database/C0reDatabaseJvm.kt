package com.c0replayer.core.database

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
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
import java.io.File
import kotlinx.coroutines.Dispatchers

// Desktop-Gegenstück zu core/database/.../C0reDatabase.kt: gleiche Entitäten, gleiche Version, gleiche DAOs
// (DatabaseParityTest prüft das). Neue Desktop-Installationen starten direkt mit dem aktuellen Schema; künftige
// Schemaänderungen brauchen hier eine Migration über SQLiteConnection.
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
    exportSchema = false,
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

        private val CALLBACK = object : Callback() {
            override fun onCreate(connection: SQLiteConnection) = prepare(connection)
            override fun onOpen(connection: SQLiteConnection) = prepare(connection)
        }

        /** FTS5-Tabellen + Trigger und Standardprofil, idempotent bei jedem Öffnen (wie auf Android). */
        private fun prepare(connection: SQLiteConnection) {
            FtsSchema.install(connection)
            connection.execSQL("INSERT OR IGNORE INTO profiles (id, name, isKids) VALUES (1, 'Default', 0)")
        }

        fun open(file: File): C0reDatabase {
            file.parentFile?.mkdirs()
            return Room.databaseBuilder<C0reDatabase>(name = file.absolutePath, factory = { C0reDatabase_Impl() })
                .configure()
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }

        fun inMemory(): C0reDatabase =
            Room.inMemoryDatabaseBuilder<C0reDatabase>(factory = { C0reDatabase_Impl() }).configure().build()

        /** v6 → v7: Pro-Eintrag-Header (`userAgent`, `referrer`) für Kanäle und VOD (gleiche Änderung wie auf Android). */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(connection: SQLiteConnection) {
                for (table in listOf("channels", "vod_items")) {
                    connection.execSQL("ALTER TABLE `$table` ADD COLUMN `userAgent` TEXT DEFAULT NULL")
                    connection.execSQL("ALTER TABLE `$table` ADD COLUMN `referrer` TEXT DEFAULT NULL")
                }
            }
        }

        private fun Builder<C0reDatabase>.configure(): Builder<C0reDatabase> = this
            .addMigrations(MIGRATION_6_7)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .addCallback(CALLBACK)
    }
}
