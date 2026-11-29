package com.c0replayer.mobile.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.c0replayer.core.datastore.ThemeMode

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD3FF),
    onPrimary = Color(0xFF00344A),
    primaryContainer = Color(0xFF004C69),
    secondary = Color(0xFFB6C9D8),
    tertiary = Color(0xFFFFB68A),
    background = Color(0xFF0E1215),
    surface = Color(0xFF0E1215),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF006689),
    primaryContainer = Color(0xFFC3E8FF),
    secondary = Color(0xFF4E616D),
    tertiary = Color(0xFF8F4D1F),
)

@Composable
fun C0reTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, dynamicColor: Boolean = true, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
