package com.c0replayer.core.database.util

import androidx.room.RoomDatabase
import androidx.room.withTransaction

/**
 * Schreibtransaktion als Suspend-Block. Android: [withTransaction] (unverändertes Verhalten);
 * die Windows-Desktop-App hat eine eigene Implementierung über Room-Verbindungen.
 */
suspend fun <R> RoomDatabase.inWriteTransaction(block: suspend () -> R): R = withTransaction(block)
