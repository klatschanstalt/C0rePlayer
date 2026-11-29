package com.c0replayer.core.database.fts

import android.database.sqlite.SQLiteException
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Volltextsuche über externe Content-Tabellen + Trigger.
 *
 * Primär wird SQLite **FTS5** genutzt. Manche Android-Builds liefern SQLite ohne das fts5-Modul aus;
 * dann fällt das Schema automatisch auf FTS4 zurück. Die MATCH-Syntax, die
 * [com.c0replayer.core.common.text.TextNormalizer.toFtsQuery] erzeugt (`token*`), ist mit beiden kompatibel,
 * und die Abfragen joinen ausschließlich über `rowid`, sodass DAOs vom Modus unabhängig sind.
 *
 * Die Trigger werden von Room nicht verwaltet und daher hier mit `IF NOT EXISTS` idempotent angelegt.
 */
object FtsSchema {

    enum class Mode { FTS5, FTS4 }

    /** Definition einer FTS-Tabelle, die eine Room-Tabelle (`content`) spiegelt. */
    data class FtsTable(val name: String, val content: String, val columns: List<String>)

    val CHANNELS = FtsTable("channel_fts", "channels", listOf("name", "groupTitle"))
    val PROGRAMS = FtsTable("epg_program_fts", "epg_programs", listOf("title", "subtitle"))
    val VOD = FtsTable("vod_fts", "vod_items", listOf("title", "genre"))

    val ALL = listOf(CHANNELS, PROGRAMS, VOD)

    fun install(db: SupportSQLiteDatabase): Mode {
        val existing = detectExistingMode(db)
        val mode = existing ?: if (isFts5Available(db)) Mode.FTS5 else Mode.FTS4
        ALL.forEach { table ->
            statementsFor(table, mode).forEach(db::execSQL)
        }
        return mode
    }

    /** Baut alle FTS-Indizes aus den Content-Tabellen neu auf (z. B. nach einem Massenimport ohne Trigger). */
    fun rebuild(db: SupportSQLiteDatabase) {
        ALL.forEach { db.execSQL("INSERT INTO ${it.name}(${it.name}) VALUES('rebuild')") }
    }

    fun detectExistingMode(db: SupportSQLiteDatabase): Mode? =
        db.query("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf<Any>(CHANNELS.name)).use { c ->
            if (!c.moveToFirst()) return null
            val sql = c.getString(0).orEmpty().lowercase()
            if ("fts5" in sql) Mode.FTS5 else Mode.FTS4
        }

    private fun isFts5Available(db: SupportSQLiteDatabase): Boolean = try {
        db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS temp.c0re_fts5_probe USING fts5(x)")
        db.execSQL("DROP TABLE IF EXISTS temp.c0re_fts5_probe")
        true
    } catch (e: SQLiteException) {
        false
    }

    fun statementsFor(table: FtsTable, mode: Mode): List<String> {
        val cols = table.columns.joinToString(", ")
        val newCols = table.columns.joinToString(", ") { "new.$it" }
        val oldCols = table.columns.joinToString(", ") { "old.$it" }
        val watched = table.columns.joinToString(", ")
        val t = table.name
        val c = table.content
        return when (mode) {
            Mode.FTS5 -> listOf(
                "CREATE VIRTUAL TABLE IF NOT EXISTS $t USING fts5($cols, content='$c', content_rowid='id', " +
                    "tokenize='unicode61 remove_diacritics 1')",
                "CREATE TRIGGER IF NOT EXISTS ${t}_ai AFTER INSERT ON $c BEGIN " +
                    "INSERT INTO $t(rowid, $cols) VALUES (new.id, $newCols); END",
                "CREATE TRIGGER IF NOT EXISTS ${t}_ad AFTER DELETE ON $c BEGIN " +
                    "INSERT INTO $t($t, rowid, $cols) VALUES ('delete', old.id, $oldCols); END",
                "CREATE TRIGGER IF NOT EXISTS ${t}_au AFTER UPDATE OF $watched ON $c BEGIN " +
                    "INSERT INTO $t($t, rowid, $cols) VALUES ('delete', old.id, $oldCols); " +
                    "INSERT INTO $t(rowid, $cols) VALUES (new.id, $newCols); END",
            )
            Mode.FTS4 -> listOf(
                "CREATE VIRTUAL TABLE IF NOT EXISTS $t USING fts4(content='$c', $cols, " +
                    "tokenize=unicode61 \"remove_diacritics=1\")",
                "CREATE TRIGGER IF NOT EXISTS ${t}_bd BEFORE DELETE ON $c BEGIN " +
                    "DELETE FROM $t WHERE docid = old.id; END",
                "CREATE TRIGGER IF NOT EXISTS ${t}_bu BEFORE UPDATE OF $watched ON $c BEGIN " +
                    "DELETE FROM $t WHERE docid = old.id; END",
                "CREATE TRIGGER IF NOT EXISTS ${t}_ai AFTER INSERT ON $c BEGIN " +
                    "INSERT INTO $t(docid, $cols) VALUES (new.id, $newCols); END",
                "CREATE TRIGGER IF NOT EXISTS ${t}_au AFTER UPDATE OF $watched ON $c BEGIN " +
                    "INSERT INTO $t(docid, $cols) VALUES (new.id, $newCols); END",
            )
        }
    }
}
