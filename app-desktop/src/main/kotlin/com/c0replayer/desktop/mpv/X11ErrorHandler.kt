package com.c0replayer.desktop.mpv

import com.sun.jna.NativeLibrary
import com.sun.jna.Platform
import com.sun.jna.Pointer

/**
 * Schützt Javas X11-Fehlerhandler unter Linux. libmpv (native Ausgabe mit `wid`) setzt beim Start einen eigenen
 * Handler und beim Beenden den Xlib-Standardhandler zurück – der beendet den Prozess bei jedem X11-Fehler, und
 * harmlose Fehler (z. B. Fokuswechsel) kommen in AWT-Programmen ständig vor. Deshalb merkt sich [capture] Javas
 * Handler vor dem Start, und [restore] setzt ihn nach dem Schließen von mpv wieder ein.
 */
internal object X11ErrorHandler {
    private val setErrorHandler by lazy {
        runCatching { NativeLibrary.getInstance("X11").getFunction("XSetErrorHandler") }.getOrNull()
    }

    @Volatile
    private var javaHandler: Pointer? = null

    /** Aktuellen (Java-)Handler merken; nur beim ersten Mal, damit nie ein mpv-Handler gespeichert wird. */
    fun capture() {
        if (!Platform.isLinux() || javaHandler != null) return
        val fn = setErrorHandler ?: return
        synchronized(this) {
            if (javaHandler != null) return
            // XSetErrorHandler liefert den bisherigen Handler; sofort wieder einsetzen.
            val previous = fn.invokePointer(arrayOf<Any?>(null))
            fn.invokePointer(arrayOf<Any?>(previous))
            javaHandler = previous
        }
    }

    fun restore() {
        if (!Platform.isLinux()) return
        val handler = javaHandler ?: return
        setErrorHandler?.invokePointer(arrayOf<Any?>(handler))
    }
}
