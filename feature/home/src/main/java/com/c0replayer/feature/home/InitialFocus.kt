package com.c0replayer.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager

/**
 * Setzt den Startfokus für D-Pad/TV/Tastatur einmalig auf [requester], sobald [ready] (erster Inhalt sichtbar).
 * Im Touch-Modus passiert nichts, damit auf Phones kein Fokusrahmen ohne Anlass erscheint.
 * Überlebt Konfigurationswechsel (kein erneutes Springen nach Drehen).
 */
@Composable
internal fun InitialFocus(requester: FocusRequester, ready: Boolean) {
    val inputModeManager = LocalInputModeManager.current
    var done by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (ready && !done && inputModeManager.inputMode == InputMode.Keyboard) {
            // requestFocus wirft, falls das Ziel (noch) nicht angehängt ist – dann bleibt der Systemfokus bestehen.
            done = runCatching { requester.requestFocus() }.isSuccess
        }
    }
}
