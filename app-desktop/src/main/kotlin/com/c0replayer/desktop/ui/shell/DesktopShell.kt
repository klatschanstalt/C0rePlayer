package com.c0replayer.desktop.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.c0replayer.core.datastore.ThemeMode
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.designsystem.component.AmbientBackground
import com.c0replayer.core.designsystem.component.GlassNavBar
import com.c0replayer.core.designsystem.component.GlassNavItem
import com.c0replayer.core.designsystem.component.GlassNavRail
import com.c0replayer.core.designsystem.glass.glassSource
import com.c0replayer.core.designsystem.glass.rememberGlassState
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.desktop.app.AppGraph

private fun ThemeMode.toC0reThemeMode(): C0reThemeMode = when (this) {
    ThemeMode.SYSTEM -> C0reThemeMode.SYSTEM
    ThemeMode.LIGHT -> C0reThemeMode.LIGHT
    ThemeMode.DARK -> C0reThemeMode.DARK
}

/** „C0re Liquid Glass“ mit den Nutzer-Präferenzen (Theme, OLED-Schwarz, Glaseffekte) – wie auf Android. */
@Composable
fun DesktopTheme(graph: AppGraph, content: @Composable () -> Unit) {
    val prefs by graph.preferences.preferences.collectAsState(initial = UserPreferences())
    C0reTheme(
        themeMode = prefs.themeMode.toC0reThemeMode(),
        oledBlack = prefs.oledBlack,
        glassEnabled = prefs.glassEffects,
        content = content,
    )
}

/** Ab dieser Fensterbreite steht die Navigation als Rail links, darunter als Leiste unten. */
private val RailMinWidth = 900.dp

/**
 * Glas-Shell wie `C0reShell` auf Android: Ambient-Hintergrund als Haze-Quelle, schwebende Glas-Navigation.
 * [banner] erscheint oben im Inhaltsbereich (z. B. Update-Hinweis).
 */
@Composable
fun DesktopShell(
    items: List<GlassNavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    banner: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val glass = rememberGlassState()
    val density = LocalDensity.current
    var navSize by remember { mutableStateOf(IntSize.Zero) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = maxWidth >= RailMinWidth
        val padding = with(density) {
            if (rail) PaddingValues(start = navSize.width.toDp()) else PaddingValues(bottom = navSize.height.toDp())
        }
        AmbientBackground(Modifier.fillMaxSize().glassSource(glass)) {
            Column(Modifier.fillMaxSize().padding(padding)) {
                banner()
                Box(Modifier.weight(1f).fillMaxSize()) { content() }
            }
        }
        if (rail) {
            GlassNavRail(items, selected, onSelect, Modifier.align(Alignment.CenterStart).onSizeChanged { navSize = it }, glass)
        } else {
            GlassNavBar(items, selected, onSelect, Modifier.align(Alignment.BottomCenter).onSizeChanged { navSize = it }, glass)
        }
    }
}
