package com.c0replayer.feature.livetv.epg

import com.c0replayer.core.model.EpgProgram

/**
 * Reine Viewport-Mathematik des EPG-Rasters (ohne Compose, daher unit-testbar).
 *
 * Horizontal wird nicht pro Pixel, sondern pro "Chunk" (Standard 30 min) neu berechnet, welche Sendungen
 * sichtbar sind. Die Pixel-Verschiebung selbst passiert in der Layout-Phase per Offset-Lambda – so löst
 * Scrollen keine Recomposition aus und das Raster bleibt bei 60 FPS flüssig.
 */
data class EpgViewport(
    val timelineStartMs: Long,
    val timelineEndMs: Long,
    val pxPerMinute: Float,
    val viewportWidthPx: Float,
    val chunkMinutes: Int = 30,
    val bufferChunks: Int = 2,
) {
    val pxPerMs: Float get() = pxPerMinute / 60_000f
    val chunkPx: Float get() = chunkMinutes * pxPerMinute
    val totalWidthPx: Float get() = (timelineEndMs - timelineStartMs) * pxPerMs
    val maxScrollPx: Float get() = (totalWidthPx - viewportWidthPx).coerceAtLeast(0f)

    fun clampScroll(scrollPx: Float): Float = scrollPx.coerceIn(0f, maxScrollPx)

    fun chunkIndex(scrollPx: Float): Int = (clampScroll(scrollPx) / chunkPx).toInt()

    /** Zeitfenster inkl. Puffer links/rechts, das für einen Chunk-Index gerendert wird. */
    fun windowForChunk(chunk: Int): LongRange {
        val chunkMs = chunkMinutes * 60_000L
        val visibleChunks = (viewportWidthPx / chunkPx).toInt() + 1
        val start = timelineStartMs + (chunk - bufferChunks).coerceAtLeast(0) * chunkMs
        val end = timelineStartMs + (chunk + visibleChunks + bufferChunks) * chunkMs
        return start until end.coerceAtMost(timelineEndMs)
    }

    fun xFor(timeMs: Long): Float = (timeMs - timelineStartMs) * pxPerMs

    fun timeAt(scrollPx: Float): Long = timelineStartMs + (scrollPx / pxPerMs).toLong()

    fun scrollFor(timeMs: Long, leadMinutes: Int = 30): Float = clampScroll(xFor(timeMs - leadMinutes * 60_000L))

    /** Sendungen, die das Fenster schneiden (Liste ist nach Startzeit sortiert → Binärsuche für den Einstieg). */
    fun visiblePrograms(programs: List<EpgProgram>, window: LongRange): List<EpgProgram> {
        if (programs.isEmpty()) return emptyList()
        var low = 0
        var high = programs.lastIndex
        while (low < high) {
            val mid = (low + high) ushr 1
            if (programs[mid].endMs <= window.first) low = mid + 1 else high = mid
        }
        val result = ArrayList<EpgProgram>()
        for (i in low until programs.size) {
            val p = programs[i]
            if (p.startMs > window.last) break
            if (p.endMs > window.first) result.add(p)
        }
        return result
    }
}
