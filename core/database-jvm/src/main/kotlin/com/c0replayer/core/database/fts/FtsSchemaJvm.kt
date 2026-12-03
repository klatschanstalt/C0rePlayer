package com.c0replayer.core.database.fts

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

// Desktop: gebündeltes SQLite enthält immer FTS5, daher kein FTS4-Rückfall.

fun FtsSchema.install(connection: SQLiteConnection): FtsSchema.Mode {
    ALL.forEach { table -> statementsFor(table, FtsSchema.Mode.FTS5).forEach(connection::execSQL) }
    return FtsSchema.Mode.FTS5
}

/** Baut alle FTS-Indizes aus den Content-Tabellen neu auf. */
fun FtsSchema.rebuild(connection: SQLiteConnection) {
    ALL.forEach { connection.execSQL("INSERT INTO ${it.name}(${it.name}) VALUES('rebuild')") }
}
