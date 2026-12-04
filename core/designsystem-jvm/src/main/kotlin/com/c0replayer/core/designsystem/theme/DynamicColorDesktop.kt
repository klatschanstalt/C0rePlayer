package com.c0replayer.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable

/** Desktop: keine Material-You-Systemfarben; die Akzentfarbe des Systems übernimmt die Desktop-Shell (SystemAccent). */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun platformDynamicColorScheme(enabled: Boolean, isDark: Boolean): ColorScheme? = null
