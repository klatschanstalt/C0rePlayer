package com.c0replayer.core.designsystem

import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.pressScale
import com.c0replayer.core.designsystem.component.skeleton
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.theme.C0reMotion
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.core.designsystem.theme.LocalC0reMotion
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Modifier.Node-Umsetzung von Fokus-Indikator, Press-Scale und Skeleton. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ModifierNodeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun elements_withSameParameters_areEqual() {
        val source = MutableInteractionSource()
        assertEquals(Modifier.c0reFocusIndication(), Modifier.c0reFocusIndication())
        assertEquals(Modifier.pressScale(source, 0.9f), Modifier.pressScale(source, 0.9f))
        assertEquals(Modifier.skeleton(animated = false), Modifier.skeleton(animated = false))
        assertEquals(Modifier, Modifier.skeleton(visible = false))
    }

    @Test
    fun focusIndication_keepsBoundsAndDoesNotCrash() {
        composeRule.setContent {
            C0reTheme(themeMode = C0reThemeMode.LIGHT, dynamicColor = false, glassEnabled = false) {
                CompositionLocalProvider(LocalC0reMotion provides C0reMotion(reducedMotion = true)) {
                    Box(Modifier.testTag("box").size(40.dp).c0reFocusIndication().focusable())
                }
            }
        }
        val before = composeRule.onNodeWithTag("box").fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("box").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("box").assertIsFocused()
        assertEquals(before, composeRule.onNodeWithTag("box").fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun skeleton_removesChildSemantics() {
        composeRule.setContent {
            C0reTheme(themeMode = C0reThemeMode.LIGHT, dynamicColor = false, glassEnabled = false) {
                Box(Modifier.size(80.dp).skeleton(animated = false)) { Text("Versteckt") }
            }
        }
        composeRule.onNodeWithText("Versteckt").assertDoesNotExist()
    }
}
