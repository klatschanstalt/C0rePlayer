package com.c0replayer.feature.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.core.data.source.SourceSummary
import com.c0replayer.core.model.Channel
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Interaktions-Tests der Startseite (Kernflows): Leerzustand mit CTA und Favoriten-Schnellstart. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeInteractionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    private fun show(
        state: HomeUiState,
        onPlayChannel: (Long) -> Unit = {},
        onOpenSettings: () -> Unit = {},
        onSelectSource: (Long?) -> Unit = {},
    ) {
        composeRule.setContent {
            C0reTheme(themeMode = C0reThemeMode.LIGHT, dynamicColor = false, oledBlack = false, glassEnabled = false) {
                HomeContent(
                    state = state,
                    onPlayChannel = onPlayChannel,
                    onResume = {},
                    onRemoveProgress = {},
                    onOpenVod = {},
                    onOpenSettings = onOpenSettings,
                    onRetry = {},
                    onSelectSource = onSelectSource,
                )
            }
        }
    }

    @Test
    fun emptyState_showsWelcomeHint_andCtaOpensSettings() {
        var opened = 0
        show(HomeUiState(isLoading = false, hasSources = false), onOpenSettings = { opened++ })

        composeRule.onNodeWithText(string(R.string.home_welcome_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.home_add_source)).assertIsDisplayed().performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun favoriteClick_invokesPlayCallback() {
        val played = mutableListOf<Long>()
        val fav = Channel(id = 7, sourceId = 1, remoteId = "c7", name = "Favorite Test Channel", streamUrl = "https://example.invalid/7.ts")
        show(
            HomeUiState(isLoading = false, hasSources = true, nowMs = 1_800_000_000_000L, favorites = listOf(fav)),
            onPlayChannel = { played += it },
        )

        composeRule.onNodeWithText("Favorite Test Channel", substring = true).performClick()
        assertThat(played).containsExactly(7L)
    }

    @Test
    fun sourcePill_opensPlaylistSheet_andSelectionIsReported() {
        val selected = mutableListOf<Long?>()
        val source = SourceSummary(
            id = 3, name = "My Test Source", type = "M3U", lastSyncMs = 0L,
            channelCount = 1, movieCount = 0, seriesCount = 0,
        )
        show(
            HomeUiState(isLoading = false, hasSources = true, nowMs = 1_800_000_000_000L, sources = listOf(source)),
            onSelectSource = { selected += it },
        )

        composeRule.onNodeWithText(string(R.string.home_all_playlists)).performClick()
        composeRule.onNodeWithText(string(R.string.home_playlists_title)).assertIsDisplayed()
        composeRule.onNodeWithText("My Test Source").performClick()
        assertThat(selected).containsExactly(3L)
    }
}
