package com.c0replayer.feature.playerui.gesture

/** Merkt sich den zuletzt gespielten Sender für „Letzter Sender“ (Umschalten zwischen zwei Sendern). */
class ZapHistory {
    private var current: Long? = null

    /** Sender, zu dem [recall] zurückspringt; `null`, solange es keinen Vorgänger gibt. */
    var previousId: Long? = null
        private set

    /** Registriert den jetzt gespielten Sender; derselbe Sender hintereinander ändert nichts. */
    fun onPlayed(channelId: Long) {
        if (channelId == current) return
        previousId = current
        current = channelId
    }

    /** Liefert den Vorgänger und vertauscht ihn mit dem aktuellen Sender (erneuter Aufruf springt zurück). */
    fun recall(): Long? {
        val target = previousId ?: return null
        previousId = current
        current = target
        return target
    }
}
