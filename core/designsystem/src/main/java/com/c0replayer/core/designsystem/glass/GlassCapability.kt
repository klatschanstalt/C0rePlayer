package com.c0replayer.core.designsystem.glass

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Ergebnis der Geräteprüfung für Glas-Effekte. */
@Immutable
data class GlassCapability(
    /** RenderEffect-Blur verfügbar (API 31+). */
    val platformSupportsBlur: Boolean,
    /** `ActivityManager.isLowRamDevice` – Blur kostet zu viel Speicher/GPU. */
    val lowRamDevice: Boolean,
    /** Systemeinstellung „Animationen entfernen“ (ANIMATOR_DURATION_SCALE == 0). */
    val reducedMotion: Boolean,
) {
    /** Blur nur, wenn die Plattform ihn kann und weder Low-RAM noch reduzierte Bewegung aktiv sind. */
    val blurSupported: Boolean get() = platformSupportsBlur && !lowRamDevice && !reducedMotion
}

/**
 * Prüft einmal pro Context, ob echte Hintergrundunschärfe sinnvoll ist. Ohne Blur zeichnen Glasflächen
 * eine nahezu deckende Fallback-Fläche – deterministisch und gut lesbar.
 */
@Composable
fun rememberGlassCapability(): GlassCapability {
    val context = LocalContext.current
    return remember(context) { detectGlassCapability(context) }
}

fun detectGlassCapability(context: Context): GlassCapability = GlassCapability(
    platformSupportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    lowRamDevice = context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true,
    reducedMotion = isAnimationDisabled(context),
)

internal fun isAnimationDisabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)
