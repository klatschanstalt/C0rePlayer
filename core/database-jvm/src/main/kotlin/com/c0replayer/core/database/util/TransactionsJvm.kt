package com.c0replayer.core.database.util

import androidx.room.RoomDatabase
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection

/** Desktop: Schreibtransaktion über die Room-Verbindungs-API (DAO-Aufrufe im Block nutzen dieselbe Verbindung). */
suspend fun <R> RoomDatabase.inWriteTransaction(block: suspend () -> R): R =
    useWriterConnection { transactor -> transactor.immediateTransaction { block() } }
