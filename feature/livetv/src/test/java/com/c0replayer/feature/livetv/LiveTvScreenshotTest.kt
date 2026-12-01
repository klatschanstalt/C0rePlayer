package com.c0replayer.feature.livetv

import com.c0replayer.core.designsystem.component.ProfileChoice
import com.c0replayer.core.designsystem.component.ProfileSwitcherButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.designsystem.theme.C0reThemeMode
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.feature.livetv.editor.CategoryEditorContent
import com.c0replayer.feature.livetv.editor.CategoryEditorState
import com.c0replayer.feature.livetv.epg.EpgContent
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots der Live-TV-Bildschirme (Senderliste, TV-Guide, Kategorien-Editor) in Phone/Tablet/TV × Hell/Dunkel.
 * Bilder entstehen nur mit `recordRoborazziDebug`. Glas im deterministischen Fallback, keine Endlos-Animationen
 * (geladener Zustand, LIVE-Badge ohne Puls); feste Zeit und Zeitzone UTC.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LiveTvScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test @Config(qualifiers = PHONE) fun channels_phone_light() = capture("channels", "phone", dark = false) { Channels() }
    @Test @Config(qualifiers = PHONE) fun channels_phone_dark() = capture("channels", "phone", dark = true) { Channels() }
    @Test @Config(qualifiers = TABLET) fun channels_tablet_light() = capture("channels", "tablet", dark = false) { Channels() }
    @Test @Config(qualifiers = TABLET) fun channels_tablet_dark() = capture("channels", "tablet", dark = true) { Channels() }
    @Test @Config(qualifiers = TV) fun channels_tv_light() = capture("channels", "tv", dark = false) { Channels() }
    @Test @Config(qualifiers = TV) fun channels_tv_dark() = capture("channels", "tv", dark = true) { Channels() }

    @Test @Config(qualifiers = PHONE) fun epg_phone_light() = capture("epg", "phone", dark = false) { Guide() }
    @Test @Config(qualifiers = PHONE) fun epg_phone_dark() = capture("epg", "phone", dark = true) { Guide() }
    @Test @Config(qualifiers = TABLET) fun epg_tablet_light() = capture("epg", "tablet", dark = false) { Guide() }
    @Test @Config(qualifiers = TABLET) fun epg_tablet_dark() = capture("epg", "tablet", dark = true) { Guide() }
    @Test @Config(qualifiers = TV) fun epg_tv_light() = capture("epg", "tv", dark = false) { Guide() }
    @Test @Config(qualifiers = TV) fun epg_tv_dark() = capture("epg", "tv", dark = true) { Guide() }

    @Test @Config(qualifiers = PHONE) fun editor_phone_light() = capture("editor", "phone", dark = false) { Editor() }
    @Test @Config(qualifiers = PHONE) fun editor_phone_dark() = capture("editor", "phone", dark = true) { Editor() }
    @Test @Config(qualifiers = TABLET) fun editor_tablet_light() = capture("editor", "tablet", dark = false) { Editor() }
    @Test @Config(qualifiers = TABLET) fun editor_tablet_dark() = capture("editor", "tablet", dark = true) { Editor() }
    @Test @Config(qualifiers = TV) fun editor_tv_light() = capture("editor", "tv", dark = false) { Editor() }
    @Test @Config(qualifiers = TV) fun editor_tv_dark() = capture("editor", "tv", dark = true) { Editor() }

    private fun capture(screen: String, size: String, dark: Boolean, content: @Composable () -> Unit) {
        composeRule.setContent {
            C0reTheme(
                themeMode = if (dark) C0reThemeMode.DARK else C0reThemeMode.LIGHT,
                dynamicColor = false,
                glassEnabled = false,
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Box { content() } }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/livetv_${screen}_${size}_${if (dark) "dark" else "light"}.png")
    }

    @Composable
    private fun Channels() {
        LiveTvContent(
            state = LiveTvUiState(
                categories = categories,
                selectedCategoryId = categories.first().id,
                channels = channels,
                nowPlaying = channels.mapNotNull { channel -> channel.epgChannelId?.let { it to nowProgram(channel) } }.toMap(),
                nowMs = NOW,
            ),
            tab = LiveTvTab.CHANNELS,
            onTabChange = {},
            onSelectCategory = {},
            onPlayChannel = {},
            onToggleFavorite = {},
            onLockAgain = {},
            onOpenCategoryEditor = {},
            onRetry = {},
            profileSlot = { ProfileSwitcherButton(active = ProfileChoice(1L, "Max", false), onClick = {}) },
            guide = {},
        )
    }

    @Composable
    private fun Guide() {
        LiveTvContent(
            state = LiveTvUiState(categories = categories, channels = channels, nowMs = NOW),
            tab = LiveTvTab.GUIDE,
            onTabChange = {},
            onSelectCategory = {},
            onPlayChannel = {},
            onToggleFavorite = {},
            onLockAgain = {},
            onOpenCategoryEditor = {},
            onRetry = {},
            profileSlot = { ProfileSwitcherButton(active = ProfileChoice(1L, "Max", false), onClick = {}) },
            guide = {
                EpgContent(
                    channels = channels,
                    isLoading = false,
                    programs = channels.mapNotNull { channel -> channel.epgChannelId?.let { it to schedule(channel) } }.toMap(),
                    reminders = setOf(reminderProgramId),
                    timelineStartMs = NOW - DAY,
                    timelineEndMs = NOW - DAY + 8 * DAY,
                    nowMs = NOW,
                    onViewportChanged = { _, _, _, _ -> },
                    onProgramClick = { _, _ -> },
                    onProgramLongClick = { _, _ -> },
                    onChannelClick = {},
                    zone = ZoneOffset.UTC,
                )
            },
        )
    }

    @Composable
    private fun Editor() {
        CategoryEditorContent(
            state = CategoryEditorState(
                kind = ContentKind.LIVE,
                categories = categories.mapIndexed { index, category ->
                    when (index) {
                        1 -> category.copy(customName = "Sport HD", isLocked = true)
                        3 -> category.copy(isHidden = true)
                        else -> category
                    }
                },
                isPinSet = true,
            ),
            onBack = {},
            onKindChange = {},
            onMove = { _, _ -> },
            onReorder = {},
            onRename = { _, _ -> },
            onToggleHidden = {},
            onToggleLocked = {},
        )
    }

    private companion object {
        const val PHONE = "w411dp-h891dp-xxhdpi"
        const val TABLET = "w1280dp-h800dp-xhdpi"
        const val TV = "w960dp-h540dp-television-xhdpi"

        const val HOUR = 3_600_000L
        const val DAY = 24 * HOUR
        val NOW: Long = LocalDateTime.of(2026, 11, 29, 20, 10).toInstant(ZoneOffset.UTC).toEpochMilli()

        val categories = listOf("News", "Sports", "Movies", "Kids", "Documentaries", "Music").mapIndexed { index, name ->
            Category(id = index + 1L, sourceId = 1, remoteId = "c$index", name = name, kind = ContentKind.LIVE, sortOrder = index)
        }

        val channels = listOf("Sample News HD", "Arena Sports", "Cinema One", "Kids World", "Nature Docs", "Music Hits", "City TV", "Weather Now")
            .mapIndexed { index, name ->
                Channel(
                    id = index + 1L,
                    sourceId = 1,
                    categoryId = 1,
                    remoteId = "ch$index",
                    name = name,
                    number = index + 1,
                    streamUrl = "https://stream.example.invalid/$index",
                    epgChannelId = if (index == 7) null else "epg$index",
                    catchupType = if (index % 2 == 0) CatchupType.XTREAM else CatchupType.NONE,
                    catchupDays = if (index % 2 == 0) 3 else 0,
                    isFavorite = index == 1,
                )
            }

        val titles = listOf("Evening News", "Match Day Live", "Feature Film", "Cartoon Hour", "Wild Planet", "Top 40", "Local Report")

        /** Raster aus Sendungen unterschiedlicher Länge rund um NOW (versetzt je Sender). */
        fun schedule(channel: Channel): List<EpgProgram> {
            val base = NOW - 6 * HOUR + (channel.id % 3) * 15 * 60_000L
            return (0 until 16).map { slot ->
                val length = if ((slot + channel.id) % 3 == 0L) 90 * 60_000L else 45 * 60_000L
                val start = base + (0 until slot).sumOf { if ((it + channel.id) % 3 == 0L) 90 * 60_000L else 45 * 60_000L }
                EpgProgram(
                    id = channel.id * 100 + slot,
                    sourceId = 1,
                    epgChannelId = channel.epgChannelId.orEmpty(),
                    startMs = start,
                    endMs = start + length,
                    title = "${titles[(slot + channel.id.toInt()) % titles.size]} ${slot + 1}",
                )
            }
        }

        fun nowProgram(channel: Channel): EpgProgram = schedule(channel).first { it.isAiringAt(NOW) }

        val reminderProgramId: Long = schedule(channels[0]).first { it.startMs > NOW }.id
    }
}
