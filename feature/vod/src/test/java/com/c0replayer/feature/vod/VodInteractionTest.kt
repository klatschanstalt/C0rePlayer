package com.c0replayer.feature.vod

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.VodItem
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Interaktions-Tests des VOD-Browsers: Titel-Klick öffnet Detail, Tab-Wechsel meldet die Art. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class VodInteractionTest {

    @get:Rule
    // Paging (collectAsLazyPagingItems) lädt über den Effekt-Kontext; mit dem v2-Standard (StandardTestDispatcher)
    // erscheinen die Elemente im Robolectric-Test nicht. Unconfined entspricht dem bisherigen Verhalten.
    @OptIn(ExperimentalCoroutinesApi::class)
    val composeRule = createComposeRule(ComposeUiTestConfig(effectContext = UnconfinedTestDispatcher()))

    private val items = listOf(
        VodItem(id = 5, sourceId = 1, remoteId = "m5", kind = ContentKind.MOVIE, title = "Unique Movie Five", year = 2026),
        VodItem(id = 6, sourceId = 1, remoteId = "m6", kind = ContentKind.MOVIE, title = "Unique Movie Six", year = 2025),
    )

    private fun show(onOpenItem: (Long) -> Unit = {}, onOpenSearch: () -> Unit = {}, kind: ContentKind = ContentKind.MOVIE) {
        composeRule.setContent {
            C0reTheme(themeMode = C0reThemeMode.LIGHT, dynamicColor = false, oledBlack = false, glassEnabled = false) {
                val paging = flowOf(PagingData.from(items)).collectAsLazyPagingItems()
                VodBrowserContent(
                    state = VodBrowserUiState(kind = kind, isLoading = false),
                    items = paging,
                    twoPane = false,
                    selectedId = null,
                    onOpenSearch = onOpenSearch,
                    onSelect = {},
                    onOpenItem = onOpenItem,
                    onOpenDownloads = {},
                    onUnlock = {},
                    onLockAgain = {},
                    onRetry = {},
                    detailPane = { Box {} },
                )
            }
        }
    }

    @Test
    fun titleClick_opensDetail() {
        val opened = mutableListOf<Long>()
        show(onOpenItem = { opened += it })
        // v2-Testregel (StandardTestDispatcher): Paging lädt eingereiht – auf das Element warten statt auf Timing hoffen.
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Unique Movie Six", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Unique Movie Six", substring = true).assertIsDisplayed().performClick()
        // v2-Testregel (StandardTestDispatcher): eingereihte Klick-Coroutinen explizit abarbeiten.
        composeRule.waitForIdle()
        assertThat(opened).containsExactly(6L)
    }

    private fun text(id: Int): String =
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    @Test
    fun searchButton_opensSearch() {
        var opened = 0
        show(onOpenSearch = { opened++ })
        composeRule.onNodeWithContentDescription(text(R.string.vod_search)).performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun title_followsFixedKind() {
        show(kind = ContentKind.SERIES)
        composeRule.onNodeWithText(text(R.string.vod_tab_series)).assertIsDisplayed()
    }

    @Test
    fun kindArgument_isParsedLeniently() {
        assertThat(VodBrowserKinds.parse("SERIES")).isEqualTo(ContentKind.SERIES)
        assertThat(VodBrowserKinds.parse("series")).isEqualTo(ContentKind.SERIES)
        assertThat(VodBrowserKinds.parse("MOVIE")).isEqualTo(ContentKind.MOVIE)
        assertThat(VodBrowserKinds.parse(null)).isEqualTo(ContentKind.MOVIE)
    }
}
