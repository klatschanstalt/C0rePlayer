package com.c0replayer.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Interaktions-Tests des Quellen-Editors: Hinzufuegen-Dialog, Klartext-Warnung bei http://, Schliessen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SourceEditorInteractionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    private fun show(initial: SourceDraft = SourceDraft(), onDismiss: () -> Unit = {}) {
        composeRule.setContent {
            C0reTheme(themeMode = C0reThemeMode.LIGHT, dynamicColor = false, oledBlack = false, glassEnabled = false) {
                SourceEditorDialog(
                    initial = initial,
                    testing = false,
                    onTest = {},
                    onSave = {},
                    onDismiss = onDismiss,
                )
            }
        }
    }

    @Test
    fun addEditor_showsAddTitle() {
        show()
        composeRule.onNodeWithText(string(R.string.settings_source_add_title)).assertIsDisplayed()
    }

    @Test
    fun httpUrl_showsCleartextWarning() {
        show(SourceDraft(name = "Test", url = "http://example.invalid/list.m3u"))
        composeRule.onNodeWithText(string(R.string.settings_source_cleartext_warning)).assertIsDisplayed()
    }

    @Test
    fun typingHttpUrl_showsCleartextWarning() {
        show()
        // Das Label ist ein eigener Text neben dem Eingabefeld (GlassTextField): Feld ueber Test-Tag finden.
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(SOURCE_URL_FIELD_TAG)))
            .performTextInput("http://example.invalid/a.m3u")
        composeRule.onNodeWithText(string(R.string.settings_source_cleartext_warning)).assertIsDisplayed()
    }

    @Test
    fun httpsUrl_showsNoWarning() {
        show(SourceDraft(name = "Test", url = "https://example.invalid/list.m3u"))
        composeRule.onNodeWithText(string(R.string.settings_source_cleartext_warning)).assertDoesNotExist()
    }

    @Test
    fun closeButton_dismisses() {
        var dismissed = 0
        show(onDismiss = { dismissed++ })
        composeRule.onNodeWithContentDescriptionCompat(string(R.string.settings_close)).performClick()
        assertThat(dismissed).isEqualTo(1)
    }
}

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onNodeWithContentDescriptionCompat(label: String) =
    onNode(androidx.compose.ui.test.hasContentDescription(label))
