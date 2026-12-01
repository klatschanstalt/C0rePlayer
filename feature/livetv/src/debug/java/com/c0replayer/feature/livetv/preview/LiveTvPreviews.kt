package com.c0replayer.feature.livetv.preview

import androidx.compose.runtime.Composable
import com.c0replayer.core.designsystem.component.ProfileChoice
import com.c0replayer.core.designsystem.component.ProfileSwitcherButton
import com.c0replayer.core.designsystem.preview.C0reDevicePreviews
import com.c0replayer.core.designsystem.preview.C0reFontScalePreviews
import com.c0replayer.core.designsystem.preview.C0reLocalePreviews
import com.c0replayer.core.designsystem.preview.C0rePreviewTheme
import com.c0replayer.core.designsystem.preview.C0reThemePreviews
import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.feature.livetv.LiveTvContent
import com.c0replayer.feature.livetv.LiveTvTab
import com.c0replayer.feature.livetv.LiveTvUiState
import com.c0replayer.feature.livetv.editor.CategoryEditorContent
import com.c0replayer.feature.livetv.editor.CategoryEditorState
import com.c0replayer.feature.livetv.epg.EpgContent
import java.time.ZoneOffset

// Deterministische Beispieldaten ohne echte Sender oder URLs; feste Zeit.
private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR
private const val NOW = 1_796_000_000_000L

private val categories = listOf("News", "Sports", "Movies", "Kids", "Documentaries", "Music").mapIndexed { index, name ->
    Category(id = index + 1L, sourceId = 1, remoteId = "c$index", name = name, kind = ContentKind.LIVE, sortOrder = index)
}

private val channels = listOf("Sample News HD", "Arena Sports", "Cinema One", "Kids World", "Nature Docs", "Music Hits", "City TV", "Weather Now")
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

private val titles = listOf("Evening News", "Match Day Live", "Feature Film", "Cartoon Hour", "Wild Planet", "Top 40", "Local Report")

private fun schedule(channel: Channel): List<EpgProgram> {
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

private fun nowProgram(channel: Channel): EpgProgram = schedule(channel).first { it.isAiringAt(NOW) }

private val reminderProgramId: Long = schedule(channels[0]).first { it.startMs > NOW }.id

@Composable
private fun LiveTvFixture(tab: LiveTvTab, state: LiveTvUiState, guide: @Composable () -> Unit = {}) {
    LiveTvContent(
        state = state,
        tab = tab,
        onTabChange = {},
        onSelectCategory = {},
        onPlayChannel = {},
        onToggleFavorite = {},
        onLockAgain = {},
        onOpenCategoryEditor = {},
        onRetry = {},
        profileSlot = { ProfileSwitcherButton(active = ProfileChoice(1L, "Max", false), onClick = {}) },
        guide = guide,
    )
}

@Composable
private fun ChannelsFixture() = LiveTvFixture(
    tab = LiveTvTab.CHANNELS,
    state = LiveTvUiState(
        categories = categories,
        selectedCategoryId = categories.first().id,
        channels = channels,
        nowPlaying = channels.mapNotNull { channel -> channel.epgChannelId?.let { it to nowProgram(channel) } }.toMap(),
        nowMs = NOW,
    ),
)

@Composable
private fun GuideFixture() = LiveTvFixture(
    tab = LiveTvTab.GUIDE,
    state = LiveTvUiState(categories = categories, channels = channels, nowMs = NOW),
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

@Composable
private fun EditorFixture() = CategoryEditorContent(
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

@C0reDevicePreviews
@C0reThemePreviews
@Composable
fun LiveTvChannelsPreview() = C0rePreviewTheme { ChannelsFixture() }

@C0reLocalePreviews
@C0reFontScalePreviews
@Composable
fun LiveTvChannelsLocaleFontPreview() = C0rePreviewTheme { ChannelsFixture() }

@C0reThemePreviews
@Composable
fun LiveTvGuidePreview() = C0rePreviewTheme { GuideFixture() }

@C0reThemePreviews
@Composable
fun LiveTvCategoryEditorPreview() = C0rePreviewTheme { EditorFixture() }
