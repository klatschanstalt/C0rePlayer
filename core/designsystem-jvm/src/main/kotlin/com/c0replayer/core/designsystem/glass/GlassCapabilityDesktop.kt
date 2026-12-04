package com.c0replayer.core.designsystem.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

/** Ergebnis der Geräteprüfung für Glas-Effekte (Desktop: Skia kann Blur immer, kein Low-RAM-Modus). */
@Immutable
data class GlassCapability(
    val platformSupportsBlur: Boolean,
    val lowRamDevice: Boolean,
    val reducedMotion: Boolean,
) {
    val blurSupported: Boolean get() = platformSupportsBlur && !lowRamDevice && !reducedMotion
}

/** Desktop: volle Glas-Effekte. */
@Composable
fun rememberGlassCapability(): GlassCapability = DesktopGlassCapability

private val DesktopGlassCapability = GlassCapability(platformSupportsBlur = true, lowRamDevice = false, reducedMotion = false)
