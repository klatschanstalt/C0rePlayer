package com.c0replayer.core.database.util

import androidx.room.RoomDatabase

/**
 * Sammelt Elemente aus einem Streaming-Parser und schreibt sie in Transaktionen à [batchSize] (Standard 1.000).
 * So bleibt der Speicherbedarf auch bei Playlists mit >100.000 Einträgen konstant.
 * Plattformunabhängig; die Transaktion kommt aus [inWriteTransaction] (Android/Desktop je eigene Datei).
 */
class BatchWriter<T>(
    private val database: RoomDatabase,
    private val batchSize: Int = DEFAULT_BATCH_SIZE,
    private val write: suspend (List<T>) -> Unit,
) {
    private val buffer = ArrayList<T>(batchSize)
    var written: Int = 0
        private set

    suspend fun add(item: T) {
        buffer.add(item)
        if (buffer.size >= batchSize) flush()
    }

    suspend fun flush() {
        if (buffer.isEmpty()) return
        val chunk = ArrayList(buffer)
        buffer.clear()
        database.inWriteTransaction { write(chunk) }
        written += chunk.size
    }

    companion object {
        const val DEFAULT_BATCH_SIZE = 1_000
    }
}

/** Schreibt eine Sequenz in Batches; Rückgabe = Anzahl geschriebener Elemente. */
suspend fun <T> RoomDatabase.writeInBatches(
    items: Sequence<T>,
    batchSize: Int = BatchWriter.DEFAULT_BATCH_SIZE,
    write: suspend (List<T>) -> Unit,
): Int {
    val writer = BatchWriter(this, batchSize, write)
    for (item in items) writer.add(item)
    writer.flush()
    return writer.written
}
