package com.c0replayer.feature.livetv

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ContentKind
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Interaktions-Tests der Senderliste: Kategorie wählen und Sender starten. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class LiveTvInteractionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val categories = listOf(
        Category(id = 1, sourceId = 1, remoteId = "c1", name = "Alpha Group", kind = ContentKind.LIVE, sortOrder = 0),
        Category(id = 2, sourceId = 1, remoteId = "c2", name = "Beta Group", kind = ContentKind.LIVE, sortOrder = 1),
    )
    private val channels = listOf(
        Channel(id = 11, sourceId = 1, categoryId = 1, remoteId = "a", name = "Test Channel One", streamUrl = "https://example.invalid/1"),
        Channel(id = 12, sourceId = 1, categoryId = 1, remoteId = "b", name = "Test Channel Two", streamUrl = "https://example.invalid/2"),
    )

    private fun show(onSelectCategory: (Category?) -> Unit = {}, onPlayChannel: (Long) -> Unit = {}) {
        composeRule.setContent {
            C0reTheme(themeMode = C0reThemeMode.LIGHT, dynamicColor = false, glassEnabled = false) {
                LiveTvContent(
                    state = LiveTvUiState(
                        categories = categories,
                        selectedCategoryId = 1,
                        channels = channels,
                        nowMs = 1_800_000_000_000L,
                    ),
                    tab = LiveTvTab.CHANNELS,
                    onTabChange = {},
                    onSelectCategory = onSelectCategory,
                    onPlayChannel = onPlayChannel,
                    onToggleFavorite = {},
                    onLockAgain = {},
                    onOpenCategoryEditor = {},
                    onRetry = {},
                    guide = {},
                )
            }
        }
    }

    @Test
    fun selectedCategory_showsChannelList() {
        show()
        composeRule.onNodeWithText("Test Channel One", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Test Channel Two", substring = true).assertIsDisplayed()
    }

    @Test
    fun categoryChipClick_reportsCategory() {
        var selected: Category? = null
        show(onSelectCategory = { selected = it })
        composeRule.onNodeWithText("Beta Group").performClick()
        assertThat(selected?.id).isEqualTo(2L)
    }

    @Test
    fun channelClick_invokesPlayCallback() {
        val played = mutableListOf<Long>()
        show(onPlayChannel = { played += it })
        composeRule.onNodeWithText("Test Channel Two", substring = true).performClick()
        assertThat(played).containsExactly(12L)
    }
}
