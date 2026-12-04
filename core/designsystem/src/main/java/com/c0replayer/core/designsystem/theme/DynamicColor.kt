package com.c0replayer.core.designsystem.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Systemfarben (Material You) ab Android 12, sonst `null` (Markenfarben). Plattformstelle von [C0reTheme];
 * Desktop-Gegenstück in :core:designsystem-jvm.
 */
@Composable
internal fun platformDynamicColorScheme(enabled: Boolean, isDark: Boolean): ColorScheme? {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val context = LocalContext.current
    return remember(context, isDark) { if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context) }
}
