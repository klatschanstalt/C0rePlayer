package com.c0replayer.desktop.app

import java.io.File

/** Datenverzeichnis der Desktop-App: Windows `%APPDATA%\C0rePlayer`, sonst `~/.local/share/c0replayer`. */
object AppDirs {
    val data: File by lazy {
        val override = System.getProperty("c0re.dataDir")
        val dir = when {
            override != null -> File(override)
            System.getenv("APPDATA") != null -> File(System.getenv("APPDATA"), "C0rePlayer")
            else -> File(System.getProperty("user.home"), ".local/share/c0replayer")
        }
        dir.apply { mkdirs() }
    }
}
