package com.c0replayer.desktop.mpv

/** Zaehlt aktive [MpvPlayer]-Instanzen (1 Haupt + 1 Mini + 4 Multi-View) und begrenzt sie. */
object PlayerRegistry {
    const val MAX_PLAYERS = 6

    private val lock = Any()
    private var active = 0

    val activeCount: Int get() = synchronized(lock) { active }

    /** Belegt einen Platz; wirft [IllegalStateException], wenn die Obergrenze erreicht ist. */
    fun register(limit: Int = MAX_PLAYERS) {
        synchronized(lock) {
            check(active < limit) { "Too many active players ($active/$limit). Close a player first." }
            active++
        }
    }

    fun unregister() {
        synchronized(lock) { if (active > 0) active-- }
    }

    /** Nur fuer Tests. */
    internal fun resetForTest() {
        synchronized(lock) { active = 0 }
    }
}
