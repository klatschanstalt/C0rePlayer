package com.c0replayer.feature.livetv.editor

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DragDropReorderTest {

    private val rows = listOf(ItemBounds(0, 0, 100), ItemBounds(1, 100, 100), ItemBounds(2, 200, 100), ItemBounds(3, 300, 100))

    @Test
    fun moved_movesElementAndIgnoresInvalidIndices() {
        val list = listOf("a", "b", "c", "d")
        assertThat(list.moved(0, 2)).containsExactly("b", "c", "a", "d").inOrder()
        assertThat(list.moved(3, 0)).containsExactly("d", "a", "b", "c").inOrder()
        assertThat(list.moved(1, 1)).isSameInstanceAs(list)
        assertThat(list.moved(-1, 2)).isSameInstanceAs(list)
        assertThat(list.moved(0, 4)).isSameInstanceAs(list)
    }

    @Test
    fun findDropTarget_requiresCrossingNeighbourCenter() {
        val dragged = rows[1]
        assertThat(findDropTarget(dragged, 0f, rows)).isNull()
        assertThat(findDropTarget(dragged, 49f, rows)).isNull()
        assertThat(findDropTarget(dragged, 51f, rows)).isEqualTo(2)
        assertThat(findDropTarget(dragged, -51f, rows)).isEqualTo(0)
        // Nur ein Schritt pro Prüfung, auch bei großem Versatz.
        assertThat(findDropTarget(dragged, 250f, rows)).isEqualTo(2)
        // Am Listenende gibt es keinen Nachbarn.
        assertThat(findDropTarget(rows[3], 80f, rows)).isNull()
        assertThat(findDropTarget(rows[0], -80f, rows)).isNull()
    }

    @Test
    fun offsetAfterSwap_keepsItemUnderFinger() {
        // Abwärts um 60 px gezogen → Tausch mit Zeile 2; Eintrag springt im Layout 100 px nach unten.
        assertThat(offsetAfterSwap(60f, rows[1], rows[2])).isEqualTo(-40f)
        // Aufwärts um -60 px → Tausch mit Zeile 0; Eintrag springt 100 px nach oben.
        assertThat(offsetAfterSwap(-60f, rows[1], rows[0])).isEqualTo(40f)
    }

    @Test
    fun simulatedDrag_producesExpectedOrder() {
        // Zeile 0 wird schrittweise über zwei Nachbarn gezogen: a b c d → b c a d.
        var order = listOf("a", "b", "c", "d")
        var dragged = rows[0]
        var offset = 0f
        repeat(25) {
            offset += 10f
            val layout = order.indices.map { ItemBounds(it, it * 100, 100) }
            val current = layout[dragged.index]
            findDropTarget(current, offset, layout)?.let { target ->
                offset = offsetAfterSwap(offset, current, layout[target])
                order = order.moved(current.index, target)
                dragged = layout[target]
            }
        }
        assertThat(order).containsExactly("b", "c", "a", "d").inOrder()
    }
}
