package com.c0replayer.desktop.app

import java.io.File

/**
 * Datenverzeichnis der Desktop-App: Windows `%APPDATA%\C0rePlayer`, Linux nach XDG `$XDG_DATA_HOME/c0replayer`
 * (Standard `~/.local/share/c0replayer`).
 */
object AppDirs {
    val data: File by lazy {
        val override = System.getProperty("c0re.dataDir")
        val dir = when {
            override != null -> File(override)
            System.getenv("APPDATA") != null -> File(System.getenv("APPDATA"), "C0rePlayer")
            !System.getenv("XDG_DATA_HOME").isNullOrBlank() -> File(System.getenv("XDG_DATA_HOME"), "c0replayer")
            else -> File(System.getProperty("user.home"), ".local/share/c0replayer")
        }
        dir.apply { mkdirs() }
    }

    /** Shader-Cache von libplacebo/mpv (natives GPU-Fenster): spart die Shader-Übersetzung ab dem zweiten Start. */
    val shaderCache: File by lazy { File(data, "shader-cache").apply { mkdirs() } }
}
