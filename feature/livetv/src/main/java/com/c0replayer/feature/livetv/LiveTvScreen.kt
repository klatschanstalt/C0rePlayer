package com.c0replayer.feature.livetv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.c0replayer.core.designsystem.layout.horizontalPadding
import com.c0replayer.core.designsystem.layout.verticalOnly
import com.c0replayer.core.designsystem.layout.verticalPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.component.GlassSegmentedTabs
import com.c0replayer.core.designsystem.component.GlassTopBar
import com.c0replayer.core.designsystem.icons.C0reIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.designsystem.component.ChannelTile
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.ErrorState
import com.c0replayer.core.designsystem.component.SkeletonBox
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.haptics.rememberC0reHaptics
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.feature.livetv.components.PinDialog
import com.c0replayer.feature.livetv.components.longPressObserver
import com.c0replayer.feature.livetv.components.menuKey
import com.c0replayer.feature.livetv.epg.EpgContent
import com.c0replayer.feature.livetv.epg.EpgViewModel

/** Reiter des Live-TV-Bildschirms. */
enum class LiveTvTab { CHANNELS, GUIDE }

@Composable
fun LiveTvRoute(
    onPlayChannel: (Long) -> Unit,
    onPlayCatchup: (channelId: Long, programId: Long) -> Unit,
    onOpenCategoryEditor: () -> Unit,
    onOpenSearch: () -> Unit,
    requestedTab: LiveTvTab? = null,
    onRequestedTabHandled: () -> Unit = {},
    viewModel: LiveTvViewModel = hiltViewModel(),
    epgViewModel: EpgViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pinRequest by viewModel.pinRequest.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(LiveTvTab.CHANNELS) }
    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            tab = requestedTab
            onRequestedTabHandled()
        }
    }
    var details by remember { mutableStateOf<Pair<Channel, EpgProgram>?>(null) }

    LiveTvContent(
        state = state,
        tab = tab,
        onTabChange = { tab = it },
        onSelectCategory = viewModel::selectCategory,
        onPlayChannel = onPlayChannel,
        onToggleFavorite = viewModel::toggleFavorite,
        onLockAgain = viewModel::lockAgain,
        onOpenCategoryEditor = onOpenCategoryEditor,
        onRetry = viewModel::retry,
        onOpenSearch = onOpenSearch,
        profileSlot = { ProfileSwitcherSlot(viewModel.profileSwitch) },
        guide = {
            val loaded by epgViewModel.loadedChannels.collectAsStateWithLifecycle()
            val programs by epgViewModel.programs.collectAsStateWithLifecycle()
            val reminders by epgViewModel.reminders.collectAsStateWithLifecycle()
            val nowMs by epgViewModel.now.collectAsStateWithLifecycle()
            EpgContent(
                channels = loaded.orEmpty(),
                isLoading = loaded == null,
                programs = programs,
                reminders = reminders,
                timelineStartMs = epgViewModel.timelineStartMs,
                timelineEndMs = epgViewModel.timelineEndMs,
                nowMs = nowMs,
                onViewportChanged = epgViewModel::onViewportChanged,
                onProgramClick = { channel, program ->
                    if (program.isAiringAt(epgViewModel.currentTimeMs())) onPlayChannel(channel.id) else details = channel to program
                },
                onProgramLongClick = { channel, program -> details = channel to program },
                onChannelClick = { onPlayChannel(it.id) },
            )
        },
    )

    details?.let { (channel, program) ->
        val reminders by epgViewModel.reminders.collectAsStateWithLifecycle()
        val nowMs by epgViewModel.now.collectAsStateWithLifecycle()
        ProgramDetailSheet(
            channel = channel,
            program = program,
            nowMs = nowMs,
            hasReminder = program.id in reminders,
            onWatch = { onPlayChannel(channel.id); details = null },
            onCatchup = { onPlayCatchup(channel.id, program.id); details = null },
            onToggleReminder = { epgViewModel.toggleReminder(channel, program) },
            onDismiss = { details = null },
        )
    }

    pinRequest?.let { request ->
        PinDialog(
            title = stringResource(R.string.livetv_locked_category),
            lastResult = request.lastResult,
            onSubmit = viewModel::submitPin,
            onDismiss = viewModel::dismissPin,
        )
    }
}

/**
 * Zustandsloser Live-TV-Bildschirm (Senderliste + TV-Guide-Slot). [guide] wird nur im Guide-Reiter komponiert,
 * damit der Guide-ViewModel-Takt nicht im Hintergrund läuft.
 */
@Composable
fun LiveTvContent(
    state: LiveTvUiState,
    tab: LiveTvTab,
    onTabChange: (LiveTvTab) -> Unit,
    onSelectCategory: (Category?) -> Unit,
    onPlayChannel: (Long) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onLockAgain: () -> Unit,
    onOpenCategoryEditor: () -> Unit,
    onRetry: () -> Unit,
    guide: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSearch: () -> Unit = {},
    profileSlot: @Composable () -> Unit = {},
) {
    val startFocus = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    // Startfokus nur bei D-Pad/Tastatur (TV), damit auf Touch-Geräten kein Fokusrahmen erscheint.
    LaunchedEffect(Unit) {
        if (inputMode == InputMode.Keyboard) runCatching { startFocus.requestFocus() }
    }
    val tabLabels = LiveTvTab.entries.map {
        stringResource(if (it == LiveTvTab.CHANNELS) R.string.livetv_tab_channels else R.string.livetv_tab_guide)
    }
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = {
            Column {
                GlassTopBar(
                    title = stringResource(R.string.livetv_nav_label),
                    actions = {
                        Row(modifier = Modifier.padding(end = C0reTheme.spacing.l - C0reTheme.spacing.s), verticalAlignment = Alignment.CenterVertically) {
                        if (state.unlocked && state.lockedCategoryIds.isNotEmpty()) {
                            GlassIconButton(
                                icon = Icons.Filled.LockOpen,
                                contentDescription = stringResource(R.string.livetv_lock_again),
                                onClick = onLockAgain,
                                modifier = Modifier.c0reFocusIndication(shape = CircleShape),
                            )
                        }
                        GlassIconButton(
                            icon = C0reIcons.Edit,
                            contentDescription = stringResource(R.string.livetv_edit_categories),
                            onClick = onOpenCategoryEditor,
                            modifier = Modifier.c0reFocusIndication(shape = CircleShape),
                        )
                        GlassIconButton(
                            icon = C0reIcons.Search,
                            contentDescription = stringResource(R.string.livetv_search),
                            onClick = onOpenSearch,
                            modifier = Modifier.c0reFocusIndication(shape = CircleShape),
                        )
                        profileSlot()
                        }
                    },
                )
                GlassSegmentedTabs(
                    tabs = tabLabels,
                    selected = tab.ordinal,
                    onSelect = { onTabChange(LiveTvTab.entries[it]) },
                    modifier = Modifier
                        .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.xs)
                        .focusRequester(startFocus),
                )
            }
        },
    ) { padding ->
        // EPG-Raster behält das volle Container-Padding; die Kanalliste nur horizontal (vertikal als contentPadding).
        val containerModifier = when (tab) {
            LiveTvTab.CHANNELS -> Modifier.horizontalPadding(padding)
            LiveTvTab.GUIDE -> Modifier.padding(padding)
        }
        Box(containerModifier.fillMaxSize()) {
            when (tab) {
                LiveTvTab.CHANNELS -> ChannelList(state, onSelectCategory, onPlayChannel, onToggleFavorite, onOpenCategoryEditor, onRetry, contentPadding = padding.verticalOnly())
                LiveTvTab.GUIDE -> guide()
            }
        }
    }
}

@Composable
private fun ChannelList(
    state: LiveTvUiState,
    onSelectCategory: (Category?) -> Unit,
    onPlay: (Long) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onOpenCategoryEditor: () -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
) {
    when {
        state.isLoading -> Box(Modifier.fillMaxSize().verticalPadding(contentPadding)) { ChannelListSkeleton() }
        state.loadFailed -> Box(Modifier.fillMaxSize().verticalPadding(contentPadding)) {
            CenteredState {
                ErrorState(message = stringResource(R.string.livetv_load_error), onRetry = onRetry)
            }
        }
        state.categories.isEmpty() && state.channels.isEmpty() -> Box(Modifier.fillMaxSize().verticalPadding(contentPadding)) {
            CenteredState {
                EmptyState(
                    title = stringResource(R.string.livetv_empty_title),
                    message = stringResource(R.string.livetv_no_channels),
                    icon = Icons.Outlined.LiveTv,
                )
            }
        }
        // Kategorie-Chips sind fixiert (keine Listenelemente): sie tragen das obere Padding, die Liste das untere.
        else -> Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
            CategoryChips(state, onSelectCategory)
            val selectedCategory = state.categories.firstOrNull { it.id == state.selectedCategoryId }
            when {
                state.selectionLocked -> CenteredState {
                    EmptyState(
                        title = stringResource(R.string.livetv_locked_category),
                        message = stringResource(R.string.livetv_category_locked_hint),
                        icon = Icons.Outlined.Lock,
                        actionLabel = stringResource(R.string.livetv_pin_unlock),
                        onAction = { onSelectCategory(selectedCategory) },
                    )
                }
                state.channels.isEmpty() && state.selectedCategoryId == FAVORITES_CATEGORY_ID -> CenteredState {
                    EmptyState(
                        title = stringResource(R.string.livetv_no_favorites_title),
                        message = stringResource(R.string.livetv_no_favorites),
                        icon = Icons.Outlined.StarOutline,
                    )
                }
                state.channels.isEmpty() -> CenteredState {
                    EmptyState(
                        title = stringResource(R.string.livetv_category_empty_title),
                        message = stringResource(R.string.livetv_category_empty),
                        actionLabel = stringResource(R.string.livetv_edit_categories),
                        onAction = onOpenCategoryEditor,
                    )
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = C0reTheme.spacing.l,
                        end = C0reTheme.spacing.l,
                        top = C0reTheme.spacing.s,
                        bottom = C0reTheme.spacing.s + contentPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
                ) {
                    items(state.channels, key = { it.id }, contentType = { "LiveTvScreen-channels" }) { channel ->
                        LiveChannelRow(
                            channel = channel,
                            program = channel.epgChannelId?.let { state.nowPlaying[it] },
                            nowMs = state.nowMs,
                            onClick = { onPlay(channel.id) },
                            onToggleFavorite = { onToggleFavorite(channel) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChips(state: LiveTvUiState, onSelectCategory: (Category?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s),
        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
    ) {
        item(key = "fav") {
            GlassChip(
                selected = state.selectedCategoryId == FAVORITES_CATEGORY_ID,
                onClick = { onSelectCategory(null) },
                label = stringResource(R.string.livetv_favorites),
                leadingIcon = C0reIcons.Favorite,
                modifier = Modifier.c0reFocusIndication(shape = CircleShape),
            )
        }
        items(state.categories, key = { it.id }, contentType = { "LiveTvScreen-categories" }) { category ->
            GlassChip(
                selected = state.selectedCategoryId == category.id,
                onClick = { onSelectCategory(category) },
                label = category.displayName,
                leadingIcon = if (category.isLocked) C0reIcons.Lock else null,
                modifier = Modifier.c0reFocusIndication(shape = CircleShape),
            )
        }
    }
}

/**
 * Senderzeile: Designsystem-[ChannelTile] (Logo/Initialen, „Jetzt läuft“, Live-Badge, minütlich tickender Fortschritt)
 * plus Favoriten-Stern. Langer Druck, Menütaste (D-Pad) und Screenreader-Aktion schalten ebenfalls den Favoriten um.
 */
@Composable
private fun LiveChannelRow(channel: Channel, program: EpgProgram?, nowMs: Long, onClick: () -> Unit, onToggleFavorite: () -> Unit) {
    val haptics = rememberC0reHaptics()
    val favoriteLabel = stringResource(if (channel.isFavorite) R.string.livetv_favorite_remove else R.string.livetv_favorite_add)
    val toggle = {
        haptics.confirm()
        onToggleFavorite()
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        ChannelTile(
            name = listOfNotNull(channel.number?.toString(), channel.name).joinToString("  "),
            logoModel = channel.logoUrl,
            onClick = onClick,
            nowPlaying = program?.title,
            progress = program?.let { TimeFormat.progress(it.startMs, it.endMs, nowMs) },
            isLive = program != null,
            liveLabel = stringResource(R.string.livetv_live_badge),
            modifier = Modifier
                .weight(1f)
                .longPressObserver { toggle() }
                .menuKey { toggle() }
                .semantics { customActions = listOf(CustomAccessibilityAction(favoriteLabel) { toggle(); true }) },
        )
        val heartScale = remember { Animatable(1f) }
        LaunchedEffect(channel.isFavorite) {
            if (channel.isFavorite) {
                heartScale.snapTo(HEART_POP_SCALE)
                heartScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
            }
        }
        GlassIconButton(
            onClick = toggle,
            contentDescription = favoriteLabel,
            modifier = Modifier
                .padding(start = C0reTheme.spacing.xs)
                .c0reFocusIndication(shape = CircleShape),
        ) {
            Icon(
                imageVector = if (channel.isFavorite) C0reIcons.Favorite else C0reIcons.FavoriteOutline,
                contentDescription = null,
                tint = if (channel.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer {
                    scaleX = heartScale.value
                    scaleY = heartScale.value
                },
            )
        }
    }
}

private const val HEART_POP_SCALE = 1.35f

@Composable
private fun ChannelListSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.s),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            repeat(3) { SkeletonBox(Modifier.size(width = 96.dp, height = 32.dp)) }
        }
        repeat(SKELETON_ROWS) {
            SkeletonBox(Modifier.fillMaxWidth().height(80.dp), shape = MaterialTheme.shapes.medium)
        }
    }
}

private const val SKELETON_ROWS = 6

@Composable
internal fun CenteredState(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
