package com.c0replayer.core.designsystem.haptics

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Einheitliches haptisches Feedback. Nutzt `View.performHapticFeedback`, respektiert damit die
 * Systemeinstellung für Vibration bei Berührung; zusätzlich app-seitig über [enabled] abschaltbar.
 */
@Stable
class C0reHaptics internal constructor(private val view: View, private val enabled: Boolean) {
    /** Bestätigung (z. B. Favorit gesetzt, Aktion erfolgreich). */
    fun confirm() = perform(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)

    /** Leichter Rasterpunkt (Slider-Stufe, Senderwechsel, Scroll-Snap). */
    fun tick() = perform(HapticFeedbackConstants.CLOCK_TICK)

    /** Ablehnung (falsche PIN, Aktion nicht möglich). */
    fun reject() = perform(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)

    /** Langer Druck (Kontextmenü). */
    fun longPress() = perform(HapticFeedbackConstants.LONG_PRESS)

    private fun perform(constant: Int) {
        if (enabled) view.performHapticFeedback(constant)
    }
}

@Composable
fun rememberC0reHaptics(enabled: Boolean = true): C0reHaptics {
    val view = LocalView.current
    return remember(view, enabled) { C0reHaptics(view, enabled) }
}
