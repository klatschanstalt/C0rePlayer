package com.c0replayer.core.designsystem.preview

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.c0replayer.core.designsystem.theme.C0reMotion
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.LocalC0reMotion
import com.c0replayer.core.designsystem.theme.C0reThemeMode

/*
 * Compose-Preview-Infrastruktur (nur Source-Set `debug`, gelangt nie in Release-Builds).
 * Rendern ohne Gerät/IDE: scripts/render-previews.sh (Android CLI `android preview render`).
 * Die Geräte entsprechen den Roborazzi-Qualifiern (Phone 411 dp, Tablet 1280 dp, TV 960 dp).
 */

const val PREVIEW_PHONE = "spec:width=411dp,height=891dp,dpi=420"
const val PREVIEW_PHONE_LANDSCAPE = "spec:width=891dp,height=411dp,dpi=420"
const val PREVIEW_FOLDABLE = "spec:width=673dp,height=841dp,dpi=420"
const val PREVIEW_TABLET = "spec:width=1280dp,height=800dp,dpi=240"
const val PREVIEW_TABLET_PORTRAIT = "spec:width=800dp,height=1280dp,dpi=240"
/** 1080p-TV: 960 × 540 dp bei xhdpi (Devices.TV_1080p wären 1920 × 1080 dp – kein reales 10-Fuß-Layout). */
const val PREVIEW_TV = "spec:width=960dp,height=540dp,dpi=320"

/** Phone/Foldable/Tablet/TV, Hoch- und Querformat (jeweils Dunkel, Englisch, Schrift 1,0). */
@Preview(name = "phone", group = "device", device = PREVIEW_PHONE, showBackground = true)
@Preview(name = "phone-landscape", group = "device", device = PREVIEW_PHONE_LANDSCAPE, showBackground = true)
@Preview(name = "foldable", group = "device", device = PREVIEW_FOLDABLE, showBackground = true)
@Preview(name = "tablet", group = "device", device = PREVIEW_TABLET, showBackground = true)
@Preview(name = "tablet-portrait", group = "device", device = PREVIEW_TABLET_PORTRAIT, showBackground = true)
@Preview(
    name = "tv",
    group = "device",
    device = PREVIEW_TV,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION or Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
)
annotation class C0reDevicePreviews

/** Hell und Dunkel auf dem Phone. Das Theme folgt `uiMode` (siehe [C0rePreviewTheme]). */
@Preview(name = "light", group = "theme", device = PREVIEW_PHONE, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "dark", group = "theme", device = PREVIEW_PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
annotation class C0reThemePreviews

/** Deutsch, Englisch und Französisch (fr fällt mangels values-fr auf Englisch zurück – bewusst geprüft). */
@Preview(name = "de", group = "locale", device = PREVIEW_PHONE, locale = "de")
@Preview(name = "en", group = "locale", device = PREVIEW_PHONE, locale = "en")
@Preview(name = "fr", group = "locale", device = PREVIEW_PHONE, locale = "fr")
annotation class C0reLocalePreviews

/** Schriftgrößen 0,85 / 1,3 / 2,0 (Android-14-Maximum) – Deutsch, da die längsten Texte. */
@Preview(name = "font-0.85", group = "font", device = PREVIEW_PHONE, locale = "de", fontScale = 0.85f)
@Preview(name = "font-1.3", group = "font", device = PREVIEW_PHONE, locale = "de", fontScale = 1.3f)
@Preview(name = "font-2.0", group = "font", device = PREVIEW_PHONE, locale = "de", fontScale = 2.0f)
annotation class C0reFontScalePreviews

/**
 * Theme-Hülle aller Previews: C0re-Theme ohne Dynamic Color, Glas im deterministischen Fallback (wie Roborazzi),
 * Hell/Dunkel aus dem `uiMode` der Preview. Reduzierte Bewegung, damit Einblendungen (Home-Stagger, Dialoge,
 * Shimmer, Live-Puls) sofort im Endzustand stehen – Previews rendern nur den ersten Frame.
 */
@Composable
fun C0rePreviewTheme(content: @Composable () -> Unit) {
    C0reTheme(
        themeMode = C0reThemeMode.SYSTEM,
        dynamicColor = false,
        oledBlack = false,
        glassEnabled = false,
    ) {
        CompositionLocalProvider(LocalC0reMotion provides C0reMotion(reducedMotion = true)) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
        }
    }
}
