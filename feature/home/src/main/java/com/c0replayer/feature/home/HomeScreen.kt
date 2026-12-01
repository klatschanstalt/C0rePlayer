package com.c0replayer.feature.home

import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.material3.ripple
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.designsystem.component.ChannelTile
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.AmbientBackground
import com.c0replayer.core.designsystem.component.ErrorState
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.component.GlassDropdownPill
import com.c0replayer.core.designsystem.component.GlassSearchBar
import com.c0replayer.core.designsystem.component.pressScale
import androidx.compose.material3.TextButton
import com.c0replayer.core.designsystem.glass.glassHighlight
import com.c0replayer.core.designsystem.haptics.rememberC0reHaptics
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.theme.OnVideoColors
import com.c0replayer.core.designsystem.component.POSTER_ASPECT_RATIO
import com.c0replayer.core.designsystem.component.PosterCard
import com.c0replayer.core.designsystem.component.ProgressStrip
import com.c0replayer.core.designsystem.component.SectionHeader
import com.c0replayer.core.designsystem.component.SkeletonBox
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.model.ChannelProgram
import com.c0replayer.core.model.WatchProgress
import java.time.format.DateTimeFormatter

@Composable
fun HomeRoute(
    onPlayChannel: (Long) -> Unit,
    onResume: (WatchProgress) -> Unit,
    onOpenVod: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenGuide: () -> Unit = {},
    onAddSource: () -> Unit = onOpenSettings,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    HomeContent(
        state = state,
        onPlayChannel = onPlayChannel,
        onResume = onResume,
        onRemoveProgress = viewModel::removeFromContinueWatching,
        onOpenVod = onOpenVod,
        onOpenSettings = onOpenSettings,
        onRetry = viewModel::retry,
        onOpenSearch = onOpenSearch,
        onOpenGuide = onOpenGuide,
        onAddSource = onAddSource,
        syncStatus = syncStatus,
        onSelectSource = viewModel::selectSource,
        onSyncSource = viewModel::syncSource,
        profileSlot = { ProfileSwitcherSlot(viewModel.profileSwitch) },
    )
}

/** Zustandslose Startseite (testbar mit Fake-State). */
@Composable
internal fun HomeContent(
    state: HomeUiState,
    onPlayChannel: (Long) -> Unit,
    onResume: (WatchProgress) -> Unit,
    onRemoveProgress: (WatchProgress) -> Unit,
    onOpenVod: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onOpenSearch: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onAddSource: () -> Unit = onOpenSettings,
    syncStatus: SyncStatus = SyncStatus.Idle,
    onSelectSource: (Long?) -> Unit = {},
    onSyncSource: (Long) -> Unit = {},
    profileSlot: @Composable () -> Unit = {},
) {
    var sheet by remember { mutableStateOf<HomeSheet>(HomeSheet.None) }
    AmbientBackground(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            HomeHeader(
                activeName = state.sources.firstOrNull { it.id == state.activeSourceId }?.name
                    ?: stringResource(R.string.home_all_playlists),
                onPillClick = { sheet = HomeSheet.Playlists },
                onAddSource = onAddSource,
                onOpenSettings = onOpenSettings,
                onOpenSearch = onOpenSearch,
                profileSlot = profileSlot,
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (state.status) {
                HomeStatus.LOADING -> HomeSkeleton()
                HomeStatus.ERROR -> CenteredState {
                    ErrorState(message = stringResource(R.string.home_error_message), onRetry = onRetry)
                }
                HomeStatus.NO_SOURCES -> CenteredState {
                    EmptyState(
                        icon = Icons.Outlined.LiveTv,
                        title = stringResource(R.string.home_welcome_title),
                        message = stringResource(R.string.home_welcome_message),
                        actionLabel = stringResource(R.string.home_add_source),
                        onAction = onOpenSettings,
                    )
                }
                HomeStatus.EMPTY -> CenteredState {
                    EmptyState(
                        icon = Icons.Outlined.Sync,
                        title = stringResource(R.string.home_empty_title),
                        message = stringResource(R.string.home_empty),
                    )
                }
                HomeStatus.CONTENT -> HomeSections(state, onPlayChannel, onResume, onRemoveProgress, onOpenVod, onOpenGuide)
            }
        }
    }
    }
    when (val current = sheet) {
        HomeSheet.None -> Unit
        HomeSheet.Playlists -> PlaylistsSheet(
            sources = state.sources,
            activeSourceId = state.activeSourceId,
            onSelect = onSelectSource,
            onInfo = { sheet = HomeSheet.Detail(it) },
            onAdd = { sheet = HomeSheet.None; onAddSource() },
            onDismiss = { sheet = HomeSheet.None },
        )
        is HomeSheet.Detail -> state.sources.firstOrNull { it.id == current.id }?.let { source ->
            PlaylistDetailSheet(
                source = source,
                onReload = { onSyncSource(source.id); sheet = HomeSheet.Sync(source.id) },
                onManage = { sheet = HomeSheet.None; onOpenSettings() },
                onDismiss = { sheet = HomeSheet.None },
            )
        }
        is HomeSheet.Sync -> SyncSheet(current.id, syncStatus, onDone = { sheet = HomeSheet.None })
    }
}

/** Welches Sheet der Startseite offen ist. */
private sealed interface HomeSheet {
    data object None : HomeSheet
    data object Playlists : HomeSheet
    data class Detail(val id: Long) : HomeSheet
    data class Sync(val id: Long) : HomeSheet
}

/** Kopf: Quellen-Pille, Profil, Menü und darunter die Suchleiste. */
@Composable
private fun HomeHeader(
    activeName: String,
    onPillClick: () -> Unit,
    onAddSource: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    profileSlot: @Composable () -> Unit,
) {
    val spacing = C0reTheme.spacing
    var menuOpen by remember { mutableStateOf(false) }
    Column(
        Modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = spacing.l, vertical = spacing.s),
        verticalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
            GlassDropdownPill(
                label = activeName,
                onClick = onPillClick,
                modifier = Modifier.weight(1f, fill = false),
                leading = { Icon(Icons.Outlined.LiveTv, contentDescription = null) },
            )
            Spacer(Modifier.weight(1f))
            profileSlot()
            Box {
                GlassIconButton(
                    icon = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.home_more_actions),
                    onClick = { menuOpen = true },
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_add_playlist)) },
                        onClick = { menuOpen = false; onAddSource() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_settings_menu)) },
                        onClick = { menuOpen = false; onOpenSettings() },
                    )
                }
            }
        }
        GlassSearchBar(
            placeholder = stringResource(R.string.home_search_placeholder),
            onClick = onOpenSearch,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun HomeSections(
    state: HomeUiState,
    onPlayChannel: (Long) -> Unit,
    onResume: (WatchProgress) -> Unit,
    onRemoveProgress: (WatchProgress) -> Unit,
    onOpenVod: (Long) -> Unit,
    onOpenGuide: () -> Unit,
) {
    // Formatter einmal pro Locale, nicht pro Karte bzw. Rekomposition.
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { LocalizedTimeFormat.time(locale) }
    val firstFocus = remember { FocusRequester() }
    val hero = state.continueWatching.firstOrNull()
    val firstSection = listOf(
        state.continueWatching.drop(1),
        state.recommendations,
        state.liveEvents,
        state.upcomingEvents,
        state.favorites,
        state.newMovies,
        state.newSeries,
    ).indexOfFirst { it.isNotEmpty() }
    InitialFocus(firstFocus, ready = hero != null || firstSection >= 0)
    fun requesterFor(section: Int): FocusRequester? = if (hero == null && section == firstSection) firstFocus else null
    val wide = LocalConfiguration.current.screenWidthDp >= WIDE_DP
    val posterWidth = if (wide) 152.dp else 128.dp
    var order = 0
    val heroOrder = if (hero != null) order++ else 0
    val favoritesOrder = order++
    val guideOrder = order++

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = C0reTheme.spacing.s, bottom = C0reTheme.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xl),
    ) {
        if (state.favorites.isNotEmpty()) {
            item(key = "section-favorites", contentType = "favorites") {
                StaggerIn(order = favoritesOrder) {
                    Column {
                        SectionHeader(title = stringResource(R.string.home_section_favorites))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.xs),
                            horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
                        ) {
                            items(state.favorites, key = { "fav-${it.id}" }) { channel ->
                                GlassChip(
                                    selected = false,
                                    onClick = { onPlayChannel(channel.id) },
                                    label = channel.name,
                                    leadingIcon = Icons.Outlined.LiveTv,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (hero != null) {
            item(key = "hero", contentType = "hero") {
                StaggerIn(order = heroOrder) {
                    HeroBanner(
                        progress = hero,
                        onClick = { onResume(hero) },
                        modifier = Modifier.padding(horizontal = C0reTheme.spacing.l).then(Modifier.focusRequester(firstFocus)),
                    )
                }
            }
        }
        section(R.string.home_section_continue_watching, state.continueWatching.drop(1), requesterFor(0), order = order++, key = { it.contentKey }) { item, mod ->
            ContinueCard(item, onClick = { onResume(item) }, onRemove = { onRemoveProgress(item) }, modifier = mod)
        }
        section(R.string.home_section_for_you, state.recommendations, requesterFor(1), order = order++, key = { "rec-${it.id}" }) { item, mod ->
            PosterCard(title = item.title, imageModel = item.posterUrl, onClick = { onOpenVod(item.id) }, subtitle = item.year?.toString(), width = posterWidth, modifier = mod)
        }
        if (state.liveEvents.isNotEmpty()) {
            item(key = "section-tv-guide", contentType = "guide") {
                StaggerIn(order = guideOrder) {
                    TvGuideSection(state.liveEvents.take(GUIDE_ROWS), state.nowMs, timeFormat, onPlayChannel, onOpenGuide)
                }
            }
        }
        section(R.string.home_section_upcoming, state.upcomingEvents, requesterFor(3), order = order++, key = { "up-${it.program.id}" }) { event, mod ->
            EventTile(event, state.nowMs, live = false, timeFormat = timeFormat, onClick = { onPlayChannel(event.channel.id) }, modifier = mod)
        }
        section(R.string.home_section_new_movies, state.newMovies, requesterFor(5), order = order++, key = { it.id }) { item, mod ->
            PosterCard(title = item.title, imageModel = item.posterUrl, onClick = { onOpenVod(item.id) }, subtitle = item.year?.toString(), width = posterWidth, modifier = mod)
        }
        section(R.string.home_section_new_series, state.newSeries, requesterFor(6), order = order++, key = { it.id }) { item, mod ->
            PosterCard(title = item.title, imageModel = item.posterUrl, onClick = { onOpenVod(item.id) }, subtitle = item.year?.toString(), width = posterWidth, modifier = mod)
        }
    }
}

private const val GUIDE_ROWS = 6
private const val WIDE_DP = 840
private const val STAGGER_MS = 70L
private const val STAGGER_MAX = 6
private val HeroMaxWidth = 960.dp
private val EventWidth = 300.dp
private val ContinueWidth = 240.dp

/**
 * Abschnitt mit Überschrift und horizontaler Reihe. [requester] markiert das erste Element als Startfokus
 * (nur für den ersten sichtbaren Abschnitt gesetzt).
 */
private fun <T> LazyListScope.section(
    @StringRes titleRes: Int,
    items: List<T>,
    requester: FocusRequester?,
    order: Int,
    key: (T) -> Any,
    content: @Composable (T, Modifier) -> Unit,
) {
    if (items.isEmpty()) return
    item(key = "section-$titleRes", contentType = "section") {
        StaggerIn(order) {
        Column {
            SectionHeader(title = stringResource(titleRes))
            LazyRow(
                contentPadding = PaddingValues(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m),
            ) {
                itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
                    val modifier = if (index == 0 && requester != null) Modifier.focusRequester(requester) else Modifier
                    content(item, modifier)
                }
            }
        }
        }
    }
}

/** Blendet [content] gestaffelt ein (Alpha + leichtes Aufsteigen); bei reduzierter Bewegung sofort sichtbar. */
@Composable
private fun StaggerIn(order: Int, content: @Composable () -> Unit) {
    val motion = C0reTheme.motion
    var visible by remember { mutableStateOf(motion.reducedMotion) }
    LaunchedEffect(Unit) {
        if (!visible) {
            delay(order.coerceAtMost(STAGGER_MAX) * STAGGER_MS)
            visible = true
        }
    }
    val progress by animateFloatAsState(if (visible) 1f else 0f, motion.effects(), label = "c0reHomeStagger")
    Box(
        Modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * RISE_PX
        },
    ) { content() }
}

private const val RISE_PX = 24f

/** Großes Glas-Banner für das zuletzt Angeschaute: Poster, Verlauf, Titel, Fortschritt und Weiter-Button. */
@Composable
private fun HeroBanner(progress: WatchProgress, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.extraLarge
    val spacing = C0reTheme.spacing
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberC0reHaptics()
    val timeLeft = stringResource(R.string.home_time_left, TimeFormat.formatDuration(progress.durationMs - progress.positionMs))
    Box(
        modifier
            .widthIn(max = HeroMaxWidth)
            .fillMaxWidth()
            .height(heroHeight())
            .pressScale(interaction, haptics = haptics)
            .c0reFocusIndication(shape = shape)
            .clip(shape)
            .background(heroBrush())
            .glassHighlight(shape)
            .clickable(interactionSource = interaction, indication = ripple(), onClick = onClick),
    ) {
        if (progress.posterUrl == null) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = spacing.l + spacing.xs).size(56.dp),
            )
        } else {
            AsyncImage(
                model = progress.posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, C0reBrand.Abyss.copy(alpha = 0.88f)))),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(spacing.l),
            verticalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            Text(
                progress.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineSmall,
                color = OnVideoColors.Content,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                GlassButton(onClick = onClick, style = GlassButtonStyle.Primary, leadingIcon = Icons.Filled.PlayArrow) {
                    Text(stringResource(R.string.home_resume))
                }
                Text(timeLeft, style = MaterialTheme.typography.bodyMedium, color = OnVideoColors.ContentSecondary)
            }
            ProgressStrip(
                progress = progress.fraction,
                trackColor = OnVideoColors.ProgressTrack,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
            )
        }
    }
}

private val HeroWideMaxHeight = 360.dp

/** Hero-Hoehe: Phone 16:9 der Breite (max. 45 % der Hoehe), Tablet/TV max. 360 dp. */
@Composable
private fun heroHeight(): Dp {
    val cfg = LocalConfiguration.current
    val width = minOf(cfg.screenWidthDp.toFloat() - 32f, HeroMaxWidth.value)
    val byWidth = (width * 9f / 16f).dp
    val cap = if (cfg.screenWidthDp >= WIDE_DP) HeroWideMaxHeight else (cfg.screenHeightDp * 0.45f).dp
    return minOf(byWidth, cap).coerceAtLeast(190.dp)
}

/** Blau/Schwarz-Platzhalter, unabhaengig von Hell/Dunkel. */
@Composable
private fun heroBrush(): Brush =
    if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        Brush.linearGradient(listOf(C0reBrand.Sky, C0reBrand.Ice))
    } else {
        Brush.linearGradient(listOf(C0reBrand.Royal, C0reBrand.DeepBlue, C0reBrand.Abyss))
    }

/**
 * Weiterschauen-Karte (16:9) mit Fortschritt. „Entfernen“ ist per langem Drücken, per Menü-Taste
 * (D-Pad/Tastatur) und als Bedienungshilfen-Aktion erreichbar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinueCard(progress: WatchProgress, onClick: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    var menuOpen by remember { mutableStateOf(false) }
    val cardInteraction = remember { MutableInteractionSource() }
    val shape = MaterialTheme.shapes.medium
    val spacing = C0reTheme.spacing
    val removeLabel = stringResource(R.string.home_remove_continue)
    val timeLeft = stringResource(R.string.home_time_left, TimeFormat.formatDuration(progress.durationMs - progress.positionMs))
    Box(modifier) {
        Column(
            modifier = Modifier
                .width(ContinueWidth)
                .pressScale(cardInteraction)
                .c0reFocusIndication(shape = shape)
                .onPreviewKeyEvent { event ->
                    val isMenuKey = event.key == Key.Menu
                    if (isMenuKey && event.type == KeyEventType.KeyUp) menuOpen = true
                    isMenuKey
                }
                .combinedClickable(interactionSource = cardInteraction, indication = ripple(), onClick = onClick, onLongClick = { menuOpen = true })
                .semantics(mergeDescendants = true) {
                    customActions = listOf(CustomAccessibilityAction(removeLabel) { onRemove(); true })
                },
            verticalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(shape)
                    .background(placeholderBrush()),
            ) {
                if (progress.posterUrl != null) {
                    AsyncImage(
                        model = progress.posterUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.home_resume),
                    tint = OnVideoColors.Content,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(48.dp)
                        .background(OnVideoColors.Scrim, CircleShape)
                        .padding(spacing.s),
                )
                ProgressStrip(
                    progress = progress.fraction,
                    trackColor = OnVideoColors.ProgressTrack,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(spacing.s),
                )
            }
            Column(Modifier.padding(horizontal = spacing.xxs)) {
                Text(
                    progress.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    timeLeft,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(removeLabel) },
                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onRemove()
                },
            )
        }
    }
}

/** Sport-/Event-Kachel auf Basis der Sender-Kachel des Designsystems: Zeitfenster und Titel als Unterzeile. */
@Composable
private fun EventTile(
    event: ChannelProgram,
    nowMs: Long,
    live: Boolean,
    timeFormat: DateTimeFormatter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val program = event.program
    val range = LocalizedTimeFormat.format(timeFormat, program.startMs) + " – " + LocalizedTimeFormat.format(timeFormat, program.endMs)
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val cardShape = MaterialTheme.shapes.large
    val surfaceMod = if (light) {
        Modifier
            .clip(cardShape)
            .background(lerp(MaterialTheme.colorScheme.surfaceContainer, C0reBrand.Ice, 0.5f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, cardShape)
    } else {
        Modifier
    }
    ChannelTile(
        name = event.channel.name,
        logoModel = event.channel.logoUrl,
        onClick = onClick,
        nowPlaying = stringResource(R.string.home_starts_at, range, program.title),
        progress = if (live) TimeFormat.progress(program.startMs, program.endMs, nowMs) else null,
        isLive = live,
        liveLabel = stringResource(R.string.home_live_badge),
        modifier = modifier.width(EventWidth).then(surfaceMod),
    )
}

@Composable
private fun placeholderBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    return Brush.linearGradient(listOf(colors.surfaceContainerHigh, colors.surfaceContainerHighest))
}

/** Zentrierter, bei großer Schrift scrollbarer Zustands-Hinweis. */
@Composable
private fun CenteredState(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

/** Lade-Layout in Form der Startseite (Abschnitte mit Karten) statt eines Spinners. */
@Composable
private fun HomeSkeleton() {
    val spacing = C0reTheme.spacing
    val loading = stringResource(R.string.home_loading)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .semantics { contentDescription = loading }
            .padding(vertical = spacing.s),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        SkeletonBox(
            Modifier
                .padding(horizontal = spacing.l)
                .widthIn(max = HeroMaxWidth)
                .fillMaxWidth()
                .height(heroHeight()),
            shape = MaterialTheme.shapes.extraLarge,
        )
        SkeletonRow(cardWidth = ContinueWidth, cardAspect = 16f / 9f)
        SkeletonRow(cardWidth = EventWidth, cardAspect = 300f / 80f)
        SkeletonRow(cardWidth = 128.dp, cardAspect = POSTER_ASPECT_RATIO)
    }
}

@Composable
private fun SkeletonRow(cardWidth: Dp, cardAspect: Float) {
    val spacing = C0reTheme.spacing
    Column(
        modifier = Modifier.padding(horizontal = spacing.l),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        SkeletonBox(
            Modifier
                .width(160.dp)
                .height(20.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
            repeat(SKELETON_CARDS) {
                SkeletonBox(
                    Modifier
                        .width(cardWidth)
                        .aspectRatio(cardAspect),
                    shape = MaterialTheme.shapes.medium,
                )
            }
        }
    }
}

private const val SKELETON_CARDS = 4

/** TV-Führer: kompakte Zeilen mit Logo, Sender + Uhrzeit, laufender Sendung und Fortschritt. */
@Composable
private fun TvGuideSection(
    events: List<ChannelProgram>,
    nowMs: Long,
    timeFormat: DateTimeFormatter,
    onPlayChannel: (Long) -> Unit,
    onShowAll: () -> Unit,
) {
    val spacing = C0reTheme.spacing
    Column(Modifier.padding(horizontal = spacing.l), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.home_section_tv_guide),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onShowAll) { Text(stringResource(R.string.home_show_all)) }
        }
        events.forEach { event ->
            val program = event.program
            val time = LocalizedTimeFormat.format(timeFormat, program.startMs)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { onPlayChannel(event.channel.id) }
                    .padding(vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.m),
            ) {
                Box(
                    Modifier.size(48.dp).clip(MaterialTheme.shapes.small).background(placeholderBrush()),
                    contentAlignment = Alignment.Center,
                ) {
                    if (event.channel.logoUrl != null) {
                        AsyncImage(
                            model = event.channel.logoUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(4.dp),
                        )
                    } else {
                        Icon(Icons.Outlined.LiveTv, contentDescription = null)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.home_starts_at, event.channel.name, time),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(program.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    ProgressStrip(
                        progress = TimeFormat.progress(program.startMs, program.endMs, nowMs),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                    )
                }
            }
        }
    }
}
