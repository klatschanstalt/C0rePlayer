package com.c0replayer.core.database.fts

/**
 * Volltextsuche über externe Content-Tabellen + Trigger.
 *
 * Primär wird SQLite **FTS5** genutzt. Manche Android-Builds liefern SQLite ohne das fts5-Modul aus;
 * dann fällt das Schema automatisch auf FTS4 zurück. Die MATCH-Syntax, die
 * [com.c0replayer.core.common.text.TextNormalizer.toFtsQuery] erzeugt (`token*`), ist mit beiden kompatibel,
 * und die Abfragen joinen ausschließlich über `rowid`, sodass DAOs vom Modus unabhängig sind.
 *
 * Die Trigger werden von Room nicht verwaltet und daher hier mit `IF NOT EXISTS` idempotent angelegt.
 * Plattformunabhängig (auch von der Windows-Desktop-App genutzt); das Anlegen auf Android steht in
 * `FtsSchemaAndroid.kt`.
 */
object FtsSchema {

    enum class Mode { FTS5, FTS4 }

    /** Definition einer FTS-Tabelle, die eine Room-Tabelle (`content`) spiegelt. */
    data class FtsTable(val name: String, val content: String, val columns: List<String>)

    val CHANNELS = FtsTable("channel_fts", "channels", listOf("name", "groupTitle"))
    val PROGRAMS = FtsTable("epg_program_fts", "epg_programs", listOf("title", "subtitle"))
    val VOD = FtsTable("vod_fts", "vod_items", listOf("title", "genre"))

    val ALL = listOf(CHANNELS, PROGRAMS, VOD)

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
