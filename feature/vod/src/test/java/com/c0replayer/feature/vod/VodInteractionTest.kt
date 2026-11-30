package com.c0replayer.feature.vod

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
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
    val composeRule = createComposeRule()

    private val items = listOf(
        VodItem(id = 5, sourceId = 1, remoteId = "m5", kind = ContentKind.MOVIE, title = "Unique Movie Five", year = 2026),
        VodItem(id = 6, sourceId = 1, remoteId = "m6", kind = ContentKind.MOVIE, title = "Unique Movie Six", year = 2025),
    )

    private fun show(onOpenItem: (Long) -> Unit = {}, onSelectKind: (ContentKind) -> Unit = {}) {
        composeRule.setContent {
            C0reTheme(themeMode = C0reThemeMode.LIGHT, dynamicColor = false, oledBlack = false, glassEnabled = false) {
                val paging = flowOf(PagingData.from(items)).collectAsLazyPagingItems()
                VodBrowserContent(
                    state = VodBrowserUiState(isLoading = false),
                    items = paging,
                    twoPane = false,
                    selectedId = null,
                    onSelectKind = onSelectKind,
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
        composeRule.onNodeWithText("Unique Movie Six", substring = true).assertIsDisplayed().performClick()
        assertThat(opened).containsExactly(6L)
    }

    @Test
    fun seriesTabClick_reportsKind() {
        val kinds = mutableListOf<ContentKind>()
        show(onSelectKind = { kinds += it })
        composeRule.onNodeWithText(
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(R.string.vod_tab_series),
        ).performClick()
        assertThat(kinds).containsExactly(ContentKind.SERIES)
    }
}
