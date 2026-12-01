package com.c0replayer.feature.search

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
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

/** Interaktions-Tests der Suche: Eingabe meldet onQueryChange, Verlaufseintrag und Intro. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SearchInteractionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    private fun show(state: SearchUiState, onQueryChange: (String) -> Unit = {}, onHistoryEntry: (String) -> Unit = {}) {
        composeRule.setContent {
            C0reTheme(themeMode = C0reThemeMode.LIGHT, dynamicColor = false, oledBlack = false, glassEnabled = false) {
                var text by remember { mutableStateOf("") }
                SearchContent(
                    state = state,
                    queryText = text,
                    snackbarHostState = remember { SnackbarHostState() },
                    onQueryChange = {
                        text = it
                        onQueryChange(it)
                    },
                    onClear = {},
                    onSubmit = {},
                    onSelectFilter = {},
                    onOpen = {},
                    onHistoryEntry = onHistoryEntry,
                    onClearHistory = {},
                    onRetry = {},
                    autoFocusSearchField = false,
                )
            }
        }
    }

    @Test
    fun intro_isShownWithoutQuery() {
        show(SearchUiState())
        composeRule.onNodeWithText(string(R.string.search_intro_title)).assertIsDisplayed()
    }

    @Test
    fun typing_invokesOnQueryChange() {
        val queries = mutableListOf<String>()
        show(SearchUiState(), onQueryChange = { queries += it })
        composeRule.onNodeWithText(string(R.string.search_placeholder)).performTextInput("abc")
        // GlassTextField meldet Eingaben über TextFieldState/snapshotFlow; v2-Testregel arbeitet das eingereiht ab.
        composeRule.waitForIdle()
        assertThat(queries.last()).isEqualTo("abc")
    }

    @Test
    fun historyEntryClick_invokesCallback() {
        val picked = mutableListOf<String>()
        show(SearchUiState(history = listOf("sample news", "documentary")), onHistoryEntry = { picked += it })
        composeRule.onNodeWithText("documentary").performClick()
        assertThat(picked).containsExactly("documentary")
    }
}
