package com.c0replayer.core.designsystem.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

/** Desktop: kein haptisches Feedback (No-op, gleiche API wie Android). */
@Stable
class C0reHaptics internal constructor(@Suppress("unused") private val enabled: Boolean) {
    fun confirm() = Unit
    fun tick() = Unit
    fun reject() = Unit
    fun longPress() = Unit
}

@Composable
fun rememberC0reHaptics(enabled: Boolean = true): C0reHaptics = androidx.compose.runtime.remember(enabled) { C0reHaptics(enabled) }
