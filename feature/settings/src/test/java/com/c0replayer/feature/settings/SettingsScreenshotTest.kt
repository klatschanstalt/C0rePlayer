package com.c0replayer.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.c0replayer.core.data.sync.SyncPhase
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.datastore.ThemeMode
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots der Einstellungs-Übersicht und der Seite „Erscheinungsbild“ in Phone/Tablet/TV × Hell/Dunkel.
 * Auf Tablet/TV (≥ 840 dp) zweispaltig. Bilder nur mit `recordRoborazziDebug`; Glas im Fallback.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test @Config(qualifiers = PHONE) fun overview_phone_light() = capture("overview", "phone", dark = false, section = null)
    @Test @Config(qualifiers = PHONE) fun overview_phone_dark() = capture("overview", "phone", dark = true, section = null)
    @Test @Config(qualifiers = TABLET) fun overview_tablet_light() = capture("overview", "tablet", dark = false, section = null)
    @Test @Config(qualifiers = TABLET) fun overview_tablet_dark() = capture("overview", "tablet", dark = true, section = null)
    @Test @Config(qualifiers = TV) fun overview_tv_light() = capture("overview", "tv", dark = false, section = null)
    @Test @Config(qualifiers = TV) fun overview_tv_dark() = capture("overview", "tv", dark = true, section = null)

    @Test @Config(qualifiers = PHONE) fun appearance_phone_light() = capture("appearance", "phone", dark = false, section = SettingsSection.APPEARANCE)
    @Test @Config(qualifiers = PHONE) fun appearance_phone_dark() = capture("appearance", "phone", dark = true, section = SettingsSection.APPEARANCE)
    @Test @Config(qualifiers = TABLET) fun appearance_tablet_light() = capture("appearance", "tablet", dark = false, section = SettingsSection.APPEARANCE)
    @Test @Config(qualifiers = TABLET) fun appearance_tablet_dark() = capture("appearance", "tablet", dark = true, section = SettingsSection.APPEARANCE)
    @Test @Config(qualifiers = TV) fun appearance_tv_light() = capture("appearance", "tv", dark = false, section = SettingsSection.APPEARANCE)
    @Test @Config(qualifiers = TV) fun appearance_tv_dark() = capture("appearance", "tv", dark = true, section = SettingsSection.APPEARANCE)

    @Test @Config(qualifiers = PHONE) fun sourceDetail_phone_light() = captureDetail(dark = false, running = false)
    @Test @Config(qualifiers = PHONE) fun sourceSync_phone_dark() = captureDetail(dark = true, running = true)

    private fun captureDetail(dark: Boolean, running: Boolean) {
        val source = SourceConfig(id = 1, name = "Sample", type = SourceType.XTREAM, url = "https://example.invalid", username = "user")
        val status: SyncStatus = if (running) SyncStatus.Running(1, "Sample", SyncPhase.CHANNELS, 1200) else SyncStatus.Idle
        composeRule.setContent {
            C0reTheme(
                themeMode = if (dark) C0reThemeMode.DARK else C0reThemeMode.LIGHT,
                dynamicColor = false,
                glassEnabled = false,
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SourceDetailPage(source = source, status = status, actions = object : SettingsActions {}, onBack = null, modifier = Modifier.fillMaxSize())
                }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/settings_${if (running) "source_sync" else "source_detail"}_phone_${if (dark) "dark" else "light"}.png")
    }

    private fun capture(screen: String, size: String, dark: Boolean, section: SettingsSection?) {
        val state = SettingsUiState(preferences = UserPreferences(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT, oledBlack = false))
        composeRule.setContent {
            C0reTheme(
                themeMode = if (dark) C0reThemeMode.DARK else C0reThemeMode.LIGHT,
                dynamicColor = false,
                glassEnabled = false,
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box {
                        SettingsContent(
                            state = state,
                            diagnostics = DiagnosticsInfo(appVersion = "2.0.0", androidRelease = "15", sdkInt = 35, device = "Sample Device"),
                            crashReport = null,
                            selected = section,
                            onSelect = {},
                            actions = object : SettingsActions {},
                            sdkInt = 35,
                        )
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/settings_${screen}_${size}_${if (dark) "dark" else "light"}.png")
    }

    private companion object {
        const val PHONE = "w411dp-h891dp-xxhdpi"
        const val TABLET = "w1280dp-h800dp-xhdpi"
        const val TV = "w960dp-h540dp-television-xhdpi"
    }
}
