package com.c0replayer.mobile.display

/** Anzeigemodus (Auflösung + Bildrate); entspricht `Display.Mode`, aber JVM-testbar. */
data class RefreshMode(val id: Int, val width: Int, val height: Int, val refreshRate: Float)

/**
 * Reine Entscheidung für die adaptive Bildwiederholrate der Oberfläche (außerhalb der Wiedergabe).
 * Der Player stellt die Bildrate während des Videos selbst ein und gibt sie danach frei (id 0).
 */
object RefreshRatePolicy {
    /**
     * Modus-ID mit der höchsten Bildrate bei unveränderter Auflösung, oder `null`, wenn nichts zu tun ist
     * (Energiesparmodus, Wiedergabe aktiv, aktueller Modus schon am schnellsten).
     */
    fun pickHighest(modes: List<RefreshMode>, current: RefreshMode, powerSave: Boolean, playbackActive: Boolean): Int? {
        if (powerSave || playbackActive) return null
        val best = modes
            .filter { it.width == current.width && it.height == current.height }
            .maxByOrNull { it.refreshRate }
            ?: return null
        return if (best.refreshRate > current.refreshRate + EPSILON) best.id else null
    }

    private const val EPSILON = 0.5f
}
