package com.c0replayer.core.common.id

/**
 * Deterministische, positive 63-Bit-IDs (FNV-1a 64) aus Quelle + Schlüssel.
 * Ermöglicht idempotente Upserts beim erneuten Import einer Playlist, ohne vorher lesen zu müssen,
 * und liefert ganzzahlige rowids für die FTS-Tabellen.
 */
object StableId {
    private const val FNV_OFFSET = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
    private const val FNV_PRIME = 0x100000001b3L

    fun of(vararg parts: Any?): Long {
        var hash = FNV_OFFSET
        parts.forEachIndexed { index, part ->
            if (index > 0) hash = mix(hash, 0x1F) // Unit-Separator verhindert "ab"+"c" == "a"+"bc"
            val text = part?.toString() ?: "\u0000"
            for (ch in text) {
                hash = mix(hash, ch.code and 0xFF)
                hash = mix(hash, ch.code ushr 8)
            }
        }
        val positive = hash and Long.MAX_VALUE
        return if (positive == 0L) 1L else positive
    }

    private fun mix(hash: Long, byte: Int): Long = (hash xor byte.toLong()) * FNV_PRIME
}
