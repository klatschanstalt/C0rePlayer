package com.c0replayer.core.database

import androidx.sqlite.db.SupportSQLiteDatabase
import com.c0replayer.core.common.url.SourceUrls

/**
 * Migration v5 → v6 (Audit CP-01): schreibt gespeicherte Stream-/Bild-URLs mit Zugangsdaten in credential-freie
 * Platzhalter (`c0re://source/...`, siehe [SourceUrls]) um. IDs und `contentKey`s sind nicht URL-basiert
 * (StableId nutzt Quelle + Remote-ID) und bleiben daher unverändert; Favoriten, Fortschritt und Download-Zuordnung
 * bleiben erhalten. Die Verarbeitung läuft in Blöcken, damit große Playlists nicht komplett im RAM liegen.
 */
internal object CredentialUrlMigration {
    private const val CHUNK = 1_000

    private class Src(val id: Long, val type: String, val url: String)

    private class Column(val name: String, val isStream: Boolean)

    fun run(db: SupportSQLiteDatabase) {
        val sources = loadSources(db)
        rewriteOwnSource(db, "channels", sources, Column("streamUrl", true), Column("logoUrl", false))
        rewriteOwnSource(db, "vod_items", sources, Column("streamUrl", true), Column("posterUrl", false), Column("backdropUrl", false))
        rewriteOwnSource(db, "episodes", sources, Column("streamUrl", true), Column("thumbnailUrl", false))
        rewriteByContent(db, "watch_progress", "type", "itemId", keyed = false, sources, Column("streamUrl", true), Column("posterUrl", false))
        rewriteByContent(db, "downloads", "contentKey", null, keyed = true, sources, Column("uri", true), Column("posterUrl", false))
    }

    private fun loadSources(db: SupportSQLiteDatabase): List<Src> = buildList {
        db.query("SELECT id, type, url FROM sources").use { c ->
            while (c.moveToNext()) add(Src(c.getLong(0), c.getString(1).orEmpty(), c.getString(2).orEmpty()))
        }
    }

    /** channels / vod_items / episodes: die Quelle steht in der Zeile selbst (`sourceId`). */
    private fun rewriteOwnSource(db: SupportSQLiteDatabase, table: String, sources: List<Src>, vararg columns: Column) {
        val byId = sources.associateBy { it.id }
        forEachChunk(db, table, "sourceId", columns) { rowId, values ->
            val source = byId[values.sourceId]
            columns.mapIndexedNotNull { i, column ->
                convert(values.urls[i], column.isStream, source, sources, knownSource = source != null)?.let { column.name to it }
            }.also { updates -> if (updates.isNotEmpty()) update(db, table, rowId, updates) }
        }
    }

    /**
     * watch_progress / downloads: die Quelle wird über das referenzierte Element ermittelt
     * (`type`+`itemId` bzw. `contentKey` = `{typ}:{id}`).
     */
    private fun rewriteByContent(
        db: SupportSQLiteDatabase,
        table: String,
        typeOrKeyColumn: String,
        itemIdColumn: String?,
        keyed: Boolean,
        sources: List<Src>,
        vararg columns: Column,
    ) {
        val byId = sources.associateBy { it.id }
        val extra = if (itemIdColumn == null) typeOrKeyColumn else "$typeOrKeyColumn, $itemIdColumn"
        forEachChunk(db, table, extra, columns) { rowId, values ->
            val updates = columns.mapIndexedNotNull { i, column ->
                val url = values.urls[i]
                if (url.isNullOrBlank() || SourceUrls.isPlaceholder(url)) return@mapIndexedNotNull null
                val hint = hintSourceId(db, keyed, values)
                convert(url, column.isStream, hint?.let { byId[it] }, sources, knownSource = hint != null && byId.containsKey(hint))
                    ?.let { column.name to it }
            }
            if (updates.isNotEmpty()) update(db, table, rowId, updates)
        }
    }

    private class Row(val sourceId: Long, val typeOrKey: String?, val itemId: Long, val urls: List<String?>)

    private fun hintSourceId(db: SupportSQLiteDatabase, keyed: Boolean, row: Row): Long? {
        val (type, itemId) = if (keyed) {
            val key = row.typeOrKey.orEmpty()
            key.substringBefore(':').lowercase() to (key.substringAfter(':', "").toLongOrNull() ?: return null)
        } else {
            row.typeOrKey.orEmpty().lowercase() to row.itemId
        }
        val table = when (type) {
            "movie", "series" -> "vod_items"
            "episode" -> "episodes"
            "live" -> "channels"
            "catchup" -> "epg_programs"
            else -> return null
        }
        return db.query("SELECT sourceId FROM $table WHERE id = ?", arrayOf<Any?>(itemId)).use { c ->
            if (c.moveToFirst()) c.getLong(0) else null
        }
    }

    private fun convert(url: String?, isStream: Boolean, source: Src?, sources: List<Src>, knownSource: Boolean): String? {
        if (url.isNullOrBlank() || SourceUrls.isPlaceholder(url)) return null
        val candidate = source ?: sources.firstOrNull { url.startsWith(it.url.trim().trimEnd('/') + "/", ignoreCase = true) }
        if (candidate != null) {
            // Bekannte Quelle: nur deren Regeln anwenden (M3U/Stremio bleiben unangetastet).
            return SourceUrls.sanitizeStored(url, candidate.id, candidate.type, candidate.url, isStream)
        }
        if (knownSource) return null
        // Quelle nicht mehr ermittelbar: Zugangsdaten trotzdem entfernen (unauflösbarer Platzhalter statt Klartext).
        if (isStream) SourceUrls.sanitizeStored(url, 0L, "XTREAM", "", true)?.let { return it }
        return if (SourceUrls.hasCredentialParams(url)) SourceUrls.stripCredentialParams(url) else null
    }

    private fun update(db: SupportSQLiteDatabase, table: String, rowId: Long, updates: List<Pair<String, String>>) {
        val set = updates.joinToString(", ") { "${it.first} = ?" }
        val args = ArrayList<Any?>(updates.size + 1)
        updates.forEach { args += it.second }
        args += rowId
        db.execSQL("UPDATE $table SET $set WHERE rowid = ?", args.toTypedArray())
    }

    private fun forEachChunk(
        db: SupportSQLiteDatabase,
        table: String,
        extraSelect: String,
        columns: Array<out Column>,
        block: (rowId: Long, row: Row) -> Unit,
    ) {
        val urlSelect = columns.joinToString(", ") { it.name }
        val ownSource = extraSelect == "sourceId"
        var last = Long.MIN_VALUE
        while (true) {
            val rows = ArrayList<Pair<Long, Row>>(CHUNK)
            db.query(
                "SELECT rowid, $extraSelect, $urlSelect FROM $table WHERE rowid > ? ORDER BY rowid LIMIT $CHUNK",
                arrayOf<Any?>(last),
            ).use { c ->
                val extraCount = if (extraSelect.contains(',')) 2 else 1
                while (c.moveToNext()) {
                    val rowId = c.getLong(0)
                    val urls = columns.indices.map { i -> if (c.isNull(1 + extraCount + i)) null else c.getString(1 + extraCount + i) }
                    val row = when {
                        ownSource -> Row(c.getLong(1), null, 0, urls)
                        extraCount == 2 -> Row(0, c.getString(1), c.getLong(2), urls)
                        else -> Row(0, c.getString(1), 0, urls)
                    }
                    rows += rowId to row
                }
            }
            if (rows.isEmpty()) return
            rows.forEach { (rowId, row) -> block(rowId, row) }
            last = rows.last().first
        }
    }
}
