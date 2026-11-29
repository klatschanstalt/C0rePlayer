package com.c0replayer.feature.livetv.editor

/** Gibt eine neue Liste zurück, in der das Element an [from] an Position [to] verschoben wurde. Ungültige Indizes: unverändert. */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    val result = toMutableList()
    result.add(to, result.removeAt(from))
    return result
}

/** Lage eines sichtbaren Listeneintrags (Pixel entlang der Scrollachse). */
internal data class ItemBounds(val index: Int, val offset: Int, val size: Int) {
    val center: Float get() = offset + size / 2f
}

/**
 * Ermittelt beim Ziehen das Ziel: Liegt die Mitte des gezogenen Eintrags (Layoutlage + [dragOffset]) über der Mitte
 * eines Nachbarn hinaus, wird dessen Index geliefert – sonst `null`. Es wird jeweils nur der unmittelbare Nachbar
 * in Zugrichtung geprüft; so entstehen auch bei schnellen Bewegungen nachvollziehbare Einzelschritte.
 */
internal fun findDropTarget(dragged: ItemBounds, dragOffset: Float, visible: List<ItemBounds>): Int? {
    val draggedCenter = dragged.center + dragOffset
    return when {
        dragOffset > 0f -> visible.firstOrNull { it.index == dragged.index + 1 }?.takeIf { draggedCenter > it.center }?.index
        dragOffset < 0f -> visible.firstOrNull { it.index == dragged.index - 1 }?.takeIf { draggedCenter < it.center }?.index
        else -> null
    }
}

/**
 * Korrigiert den Zieh-Versatz nach einem Tausch, damit der Eintrag unter dem Finger bleibt: Der Eintrag springt
 * im Layout an die Lage des Ziels, also wird der Versatz um diese Differenz verringert.
 */
internal fun offsetAfterSwap(dragOffset: Float, dragged: ItemBounds, target: ItemBounds): Float {
    // Abwärts: Der gezogene Eintrag landet unterhalb des Ziels (neuer Start = Ziel-Ende - eigene Größe).
    val newOffset = if (target.index > dragged.index) target.offset + target.size - dragged.size else target.offset
    return dragOffset - (newOffset - dragged.offset)
}
