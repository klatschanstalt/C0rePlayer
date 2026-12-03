package com.c0replayer.core.data.storage

import java.io.File

/** Privates Datenverzeichnis der App (Android: `Context.filesDir`, Desktop: Benutzerprofil). */
fun interface AppFilesDir {
    fun get(): File
}
