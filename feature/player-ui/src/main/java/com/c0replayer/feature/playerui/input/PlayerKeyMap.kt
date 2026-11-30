package com.c0replayer.feature.playerui.input

import android.view.KeyEvent

/** Aktion des Players auf eine Taste der Fernbedienung, Tastatur oder eines Gamepads. */
sealed interface PlayerKeyAction {
    data object TogglePlayPause : PlayerKeyAction
    data object Play : PlayerKeyAction
    data object Pause : PlayerKeyAction

    /** Overlay einblenden, Fokus bleibt beim Player (Schnellmodus). */
    data object ShowOverlay : PlayerKeyAction

    /** Overlay einblenden und Fokus auf die Steuerelemente legen (Startfokus Play/Pause bzw. „Erneut versuchen“). */
    data object FocusControls : PlayerKeyAction

    data class SeekBy(val deltaMs: Long) : PlayerKeyAction
    data class Zap(val step: Int) : PlayerKeyAction

    /** Zurück zum zuvor gespielten Sender (nur Live). */
    data object RecallLastChannel : PlayerKeyAction
}

/**
 * Zustand, von dem die Tastenzuordnung abhängt.
 *
 * @param controlsFocused Fokus liegt auf einem Steuerelement (Overlay-Button, Slider, Fehlerkarte). Dann gehören
 *   Pfeil- und OK-Tasten der Fokusnavigation bzw. dem fokussierten Element und werden nicht abgefangen.
 */
data class PlayerKeyContext(
    val canSeek: Boolean,
    val canZap: Boolean,
    val controlsFocused: Boolean,
    val seekIncrementMs: Long = 10_000L,
)

/**
 * Reine Zuordnung KeyCode → [PlayerKeyAction] (JVM-testbar). `null` heißt: nicht verarbeiten, das System bzw. der
 * Fokus soll die Taste bekommen (Zurück, Lautstärke, Fokusnavigation im Overlay …).
 *
 * Schnellmodus (Fokus nicht auf den Steuerelementen):
 * - OK/Enter → Steuerelemente fokussieren (danach löst OK den fokussierten Button aus, Startfokus Play/Pause)
 * - Links/Rechts → VOD: ± Spulschritt, Live: Steuerelemente fokussieren
 * - Hoch/Runter → Live: Senderwechsel (Hoch = nächster Sender), sonst Steuerelemente fokussieren
 *
 * Medientasten wirken immer: Play/Pause, Play, Pause, Vor-/Zurückspulen, Kanal ±, Letzter Sender, Weiter/Zurück.
 */
object PlayerKeyMap {

    fun map(keyCode: Int, context: PlayerKeyContext): PlayerKeyAction? {
        val step = context.seekIncrementMs.coerceAtLeast(1_000L)
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> return PlayerKeyAction.TogglePlayPause
            KeyEvent.KEYCODE_MEDIA_PLAY -> return PlayerKeyAction.Play
            KeyEvent.KEYCODE_MEDIA_PAUSE -> return PlayerKeyAction.Pause
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD ->
                return if (context.canSeek) PlayerKeyAction.SeekBy(step) else PlayerKeyAction.ShowOverlay
            KeyEvent.KEYCODE_MEDIA_REWIND ->
                return if (context.canSeek) PlayerKeyAction.SeekBy(-step) else PlayerKeyAction.ShowOverlay
            KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_MEDIA_NEXT ->
                return if (context.canZap) PlayerKeyAction.Zap(1) else PlayerKeyAction.ShowOverlay
            KeyEvent.KEYCODE_LAST_CHANNEL ->
                return if (context.canZap) PlayerKeyAction.RecallLastChannel else PlayerKeyAction.ShowOverlay
            KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS ->
                return if (context.canZap) PlayerKeyAction.Zap(-1) else PlayerKeyAction.ShowOverlay
        }
        if (keyCode !in NAVIGATION_KEYS) return null
        // Fokus im Overlay: Pfeile/OK gehören der Fokusnavigation bzw. dem fokussierten Button.
        if (context.controlsFocused) return null
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> if (context.canSeek) PlayerKeyAction.SeekBy(-step) else PlayerKeyAction.FocusControls
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (context.canSeek) PlayerKeyAction.SeekBy(step) else PlayerKeyAction.FocusControls
            KeyEvent.KEYCODE_DPAD_UP -> if (context.canZap) PlayerKeyAction.Zap(1) else PlayerKeyAction.FocusControls
            KeyEvent.KEYCODE_DPAD_DOWN -> if (context.canZap) PlayerKeyAction.Zap(-1) else PlayerKeyAction.FocusControls
            else -> PlayerKeyAction.FocusControls
        }
    }

    /** Pfeiltasten und Bestätigen (Fernbedienung, Tastatur, Gamepad-A). */
    private val NAVIGATION_KEYS = setOf(
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
    )
}
