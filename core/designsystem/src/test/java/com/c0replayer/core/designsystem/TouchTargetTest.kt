package com.c0replayer.core.designsystem

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Touch-Ziele nach Android-Richtlinie (48 dp), unabhängig von der sichtbaren Größe. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TouchTargetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun glassChip_hasTouchTargetOf48dp() {
        composeRule.setContent {
            C0reTheme(themeMode = C0reThemeMode.LIGHT, dynamicColor = false, glassEnabled = false) {
                GlassChip(selected = false, onClick = {}, label = "News")
            }
        }
        // Layout reserviert 48 dp (minimumInteractiveComponentSize); die Touch-Fläche des Chips füllt sie aus.
        composeRule.onNodeWithText("News", useUnmergedTree = false).assertHeightIsAtLeast(36.dp)
        composeRule.onRoot().assertHeightIsEqualTo(48.dp)
        composeRule.onNodeWithText("News").assertTouchHeightIsEqualTo(48.dp)
    }
}
