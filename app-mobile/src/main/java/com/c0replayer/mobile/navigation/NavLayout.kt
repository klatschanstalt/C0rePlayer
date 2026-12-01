package com.c0replayer.mobile.navigation

import android.content.res.Configuration
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.window.core.layout.WindowSizeClass

/** Form der Hauptnavigation. */
enum class NavLayout {
    /** Glas-Leiste unten (Phone im Hochformat, schmale Fenster/Split-Screen). */
    BottomBar,

    /** Glas-Rail links (Tablet, Foldable offen, Querformat, Android TV). */
    Rail,
}

object NavLayoutPolicy {
    /**
     * Reine Entscheidung (JVM-testbar): Auf TV immer die linke Rail (D-Pad links/rechts zwischen Rail und Inhalt),
     * sonst ab mittlerer Fensterbreite (≥ 600 dp) die Rail, darunter die Bottom-Bar.
     */
    fun layoutFor(widthAtLeastMedium: Boolean, isTelevision: Boolean): NavLayout =
        if (isTelevision || widthAtLeastMedium) NavLayout.Rail else NavLayout.BottomBar

    /** `true`, wenn der UI-Modus der Konfiguration Android TV ist (entspricht UiModeManager.UI_MODE_TYPE_TELEVISION). */
    fun isTelevision(uiMode: Int): Boolean =
        (uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
}

/** Läuft die App auf Android TV? Liest den UI-Modus aus der (beobachtbaren) Konfiguration. */
@Composable
@ReadOnlyComposable
fun isTelevision(): Boolean = NavLayoutPolicy.isTelevision(LocalConfiguration.current.uiMode)

/** Adaptive Entscheidung über [currentWindowAdaptiveInfoV2]; reagiert auf Drehen, Falten und Split-Screen. */
@Composable
fun rememberNavLayout(): NavLayout {
    // V2: kennt zusätzlich die Breitenklassen L/XL; die hier genutzten Schwellen (MEDIUM/EXPANDED) bleiben gleich.
    val sizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    return NavLayoutPolicy.layoutFor(
        widthAtLeastMedium = sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND),
        isTelevision = isTelevision(),
    )
}
