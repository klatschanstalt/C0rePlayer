package com.c0replayer.core.database.fts

import android.database.sqlite.SQLiteException
import androidx.sqlite.db.SupportSQLiteDatabase

// Android-spezifisches Anlegen der FTS-Tabellen (SupportSQLite); Definitionen in [FtsSchema].

fun FtsSchema.install(db: SupportSQLiteDatabase): FtsSchema.Mode {
    val existing = detectExistingMode(db)
    val mode = existing ?: if (isFts5Available(db)) FtsSchema.Mode.FTS5 else FtsSchema.Mode.FTS4
    ALL.forEach { table ->
        statementsFor(table, mode).forEach(db::execSQL)
    }
    return mode
}

/** Baut alle FTS-Indizes aus den Content-Tabellen neu auf (z. B. nach einem Massenimport ohne Trigger). */
fun FtsSchema.rebuild(db: SupportSQLiteDatabase) {
    ALL.forEach { db.execSQL("INSERT INTO ${it.name}(${it.name}) VALUES('rebuild')") }
}

fun FtsSchema.detectExistingMode(db: SupportSQLiteDatabase): FtsSchema.Mode? =
    db.query("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf<Any>(CHANNELS.name)).use { c ->
        if (!c.moveToFirst()) return null
        val sql = c.getString(0).orEmpty().lowercase()
        if ("fts5" in sql) FtsSchema.Mode.FTS5 else FtsSchema.Mode.FTS4
    }

private fun isFts5Available(db: SupportSQLiteDatabase): Boolean = try {
    db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS temp.c0re_fts5_probe USING fts5(x)")
    db.execSQL("DROP TABLE IF EXISTS temp.c0re_fts5_probe")
    true
} catch (e: SQLiteException) {
    false
}
