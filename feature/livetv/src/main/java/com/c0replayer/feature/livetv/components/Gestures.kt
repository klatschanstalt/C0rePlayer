package com.c0replayer.feature.livetv.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Erkennt einen langen Druck, ohne die Klick-Behandlung eines inneren Elements (z. B. einer Designsystem-Kachel
 * mit eigenem `clickable`) zu ersetzen. Beobachtet im Initial-Durchlauf; nach Auslösen werden die restlichen
 * Ereignisse der Geste verbraucht, damit beim Loslassen kein zusätzlicher Klick entsteht. Bewegt sich der Finger
 * über die Touch-Schwelle (Scrollen), wird abgebrochen.
 */
internal fun Modifier.longPressObserver(onLongPress: () -> Unit): Modifier = pointerInput(onLongPress) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed || change.isConsumed) break
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            }
            Unit
        }
        if (released == null) {
            onLongPress()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
}

/**
 * D-Pad/Tastatur-Gegenstück zum langen Druck: Menütaste (bzw. Kontextmenü-Taste) löst [onMenu] aus.
 * Vor dem fokussierbaren Element in die Modifier-Kette setzen.
 */
internal fun Modifier.menuKey(onMenu: () -> Unit): Modifier = onKeyEvent { event ->
    if (event.type == KeyEventType.KeyUp && event.key == Key.Menu) {
        onMenu()
        true
    } else {
        false
    }
}
