package com.c0replayer.mobile

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.SkeletonBox
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.mobile.navigation.C0reShell
import com.c0replayer.mobile.navigation.NavLayout
import com.c0replayer.mobile.navigation.TopLevelDestination
import com.c0replayer.mobile.onboarding.OnboardingScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * App-Shell (Platzhalterinhalt) und Onboarding in Phone/Tablet/TV × LIGHT/DARK, Glas im Fallback.
 * Bilder entstehen nur mit `:app-mobile:recordRoborazziDebug`; sonst wird nur gerendert.
 * Bewusst mit schlichter Application statt der Hilt-App, damit keine Datenbank/WorkManager starten.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class AppScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test @Config(qualifiers = PHONE) fun shell_phone_light() = capture("shell", "phone", dark = false) { Shell(NavLayout.BottomBar) }
    @Test @Config(qualifiers = PHONE) fun shell_phone_dark() = capture("shell", "phone", dark = true) { Shell(NavLayout.BottomBar) }
    @Test @Config(qualifiers = TABLET) fun shell_tablet_light() = capture("shell", "tablet", dark = false) { Shell(NavLayout.Rail) }
    @Test @Config(qualifiers = TABLET) fun shell_tablet_dark() = capture("shell", "tablet", dark = true) { Shell(NavLayout.Rail) }
    @Test @Config(qualifiers = TV) fun shell_tv_light() = capture("shell", "tv", dark = false) { Shell(NavLayout.Rail) }
    @Test @Config(qualifiers = TV) fun shell_tv_dark() = capture("shell", "tv", dark = true) { Shell(NavLayout.Rail) }

    @Test @Config(qualifiers = PHONE) fun onboarding1_phone_light() = capture("onboarding-1", "phone", dark = false) { Onboarding(0) }
    @Test @Config(qualifiers = PHONE) fun onboarding1_phone_dark() = capture("onboarding-1", "phone", dark = true) { Onboarding(0) }
    @Test @Config(qualifiers = PHONE) fun onboarding2_phone_light() = capture("onboarding-2", "phone", dark = false) { Onboarding(1) }
    @Test @Config(qualifiers = PHONE) fun onboarding2_phone_dark() = capture("onboarding-2", "phone", dark = true) { Onboarding(1) }
    @Test @Config(qualifiers = PHONE) fun onboarding3_phone_light() = capture("onboarding-3", "phone", dark = false) { Onboarding(2) }
    @Test @Config(qualifiers = PHONE) fun onboarding3_phone_dark() = capture("onboarding-3", "phone", dark = true) { Onboarding(2) }
    @Test @Config(qualifiers = TABLET) fun onboarding1_tablet_light() = capture("onboarding-1", "tablet", dark = false) { Onboarding(0) }
    @Test @Config(qualifiers = TABLET) fun onboarding1_tablet_dark() = capture("onboarding-1", "tablet", dark = true) { Onboarding(0) }
    @Test @Config(qualifiers = TV) fun onboarding2_tv_light() = capture("onboarding-2", "tv", dark = false) { Onboarding(1) }
    @Test @Config(qualifiers = TV) fun onboarding2_tv_dark() = capture("onboarding-2", "tv", dark = true) { Onboarding(1) }

    private fun capture(screen: String, size: String, dark: Boolean, content: @Composable () -> Unit) {
        composeRule.setContent {
            C0reTheme(
                themeMode = if (dark) C0reThemeMode.DARK else C0reThemeMode.LIGHT,
                dynamicColor = false,
                glassEnabled = false,
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
            }
        }
        val theme = if (dark) "dark" else "light"
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/mobile_${screen}_${size}_$theme.png")
    }

    private companion object {
        const val PHONE = "w411dp-h891dp-xxhdpi"
        const val TABLET = "w1280dp-h800dp-xhdpi"
        const val TV = "w960dp-h540dp-television-xhdpi"
    }
}

@Composable
private fun Shell(layout: NavLayout) {
    C0reShell(
        layout = layout,
        destinations = TopLevelDestination.entries,
        selected = TopLevelDestination.HOME,
        onSelect = {},
    ) { padding ->
        // Platzhalterinhalt statt echter Feature-Screens (die Hilt-ViewModels benötigen).
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(C0reTheme.spacing.l),
            verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
        ) {
            Text("Placeholder", style = MaterialTheme.typography.headlineSmall)
            repeat(4) { SkeletonBox(Modifier.fillMaxWidth().height(96.dp), animated = false) }
        }
    }
}

@Composable
private fun Onboarding(page: Int) {
    OnboardingScreen(page = page, onNext = {}, onAddSource = {}, onSkip = {})
}
