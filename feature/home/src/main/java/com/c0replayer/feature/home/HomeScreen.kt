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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.font.FontWeight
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
import com.c0replayer.core.designsystem.component.ErrorState
import com.c0replayer.core.designsystem.component.POSTER_ASPECT_RATIO
import com.c0replayer.core.designsystem.component.PosterCard
import com.c0replayer.core.designsystem.component.ProgressStrip
import com.c0replayer.core.designsystem.component.SectionHeader
import com.c0replayer.core.designsystem.component.SkeletonBox
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.ChannelProgram
import com.c0replayer.core.model.WatchProgress
import java.time.format.DateTimeFormatter

@Composable
fun HomeRoute(
    onPlayChannel: (Long) -> Unit,
    onResume: (WatchProgress) -> Unit,
    onOpenVod: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(
        state = state,
        onPlayChannel = onPlayChannel,
        onResume = onResume,
        onRemoveProgress = viewModel::removeFromContinueWatching,
        onOpenVod = onOpenVod,
        onOpenSettings = onOpenSettings,
        onRetry = viewModel::retry,
    )
}

/** Zustandslose Startseite (testbar mit Fake-State). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeContent(
    state: HomeUiState,
    onPlayChannel: (Long) -> Unit,
    onResume: (WatchProgress) -> Unit,
    onRemoveProgress: (WatchProgress) -> Unit,
    onOpenVod: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.home_app_title), fontWeight = FontWeight.Bold) })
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
                HomeStatus.CONTENT -> HomeSections(state, onPlayChannel, onResume, onRemoveProgress, onOpenVod)
            }
        }
    }
}

@Composable
private fun HomeSections(
    state: HomeUiState,
    onPlayChannel: (Long) -> Unit,
    onResume: (WatchProgress) -> Unit,
    onRemoveProgress: (WatchProgress) -> Unit,
    onOpenVod: (Long) -> Unit,
) {
    // Formatter einmal pro Locale, nicht pro Karte bzw. Rekomposition.
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { LocalizedTimeFormat.time(locale) }
    val firstFocus = remember { FocusRequester() }
    val firstSection = listOf(
        state.continueWatching,
        state.recommendations,
        state.liveEvents,
        state.upcomingEvents,
        state.favorites,
        state.newMovies,
        state.newSeries,
    ).indexOfFirst { it.isNotEmpty() }
    InitialFocus(firstFocus, ready = firstSection >= 0)
    fun requesterFor(section: Int): FocusRequester? = if (section == firstSection) firstFocus else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = C0reTheme.spacing.s, bottom = C0reTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.l),
    ) {
        section(R.string.home_section_continue_watching, state.continueWatching, requesterFor(0), key = { it.contentKey }) { item, mod ->
            ContinueCard(item, onClick = { onResume(item) }, onRemove = { onRemoveProgress(item) }, modifier = mod)
        }
        section(R.string.home_section_for_you, state.recommendations, requesterFor(1), key = { "rec-${it.id}" }) { item, mod ->
            PosterCard(title = item.title, imageModel = item.posterUrl, onClick = { onOpenVod(item.id) }, subtitle = item.year?.toString(), modifier = mod)
        }
        section(R.string.home_section_live_now, state.liveEvents, requesterFor(2), key = { "live-${it.program.id}" }) { event, mod ->
            EventTile(event, state.nowMs, live = true, timeFormat = timeFormat, onClick = { onPlayChannel(event.channel.id) }, modifier = mod)
        }
        section(R.string.home_section_upcoming, state.upcomingEvents, requesterFor(3), key = { "up-${it.program.id}" }) { event, mod ->
            EventTile(event, state.nowMs, live = false, timeFormat = timeFormat, onClick = { onPlayChannel(event.channel.id) }, modifier = mod)
        }
        section(R.string.home_section_favorites, state.favorites, requesterFor(4), key = { it.id }) { channel, mod ->
            ChannelTile(
                name = channel.name,
                logoModel = channel.logoUrl,
                onClick = { onPlayChannel(channel.id) },
                modifier = mod.width(FavoriteWidth),
            )
        }
        section(R.string.home_section_new_movies, state.newMovies, requesterFor(5), key = { it.id }) { item, mod ->
            PosterCard(title = item.title, imageModel = item.posterUrl, onClick = { onOpenVod(item.id) }, subtitle = item.year?.toString(), modifier = mod)
        }
        section(R.string.home_section_new_series, state.newSeries, requesterFor(6), key = { it.id }) { item, mod ->
            PosterCard(title = item.title, imageModel = item.posterUrl, onClick = { onOpenVod(item.id) }, subtitle = item.year?.toString(), modifier = mod)
        }
    }
}

private val FavoriteWidth = 240.dp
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
    key: (T) -> Any,
    content: @Composable (T, Modifier) -> Unit,
) {
    if (items.isEmpty()) return
    item(key = "section-$titleRes", contentType = "section") {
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

/**
 * Weiterschauen-Karte (16:9) mit Fortschritt. „Entfernen“ ist per langem Drücken, per Menü-Taste
 * (D-Pad/Tastatur) und als Bedienungshilfen-Aktion erreichbar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinueCard(progress: WatchProgress, onClick: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    var menuOpen by remember { mutableStateOf(false) }
    val shape = MaterialTheme.shapes.medium
    val spacing = C0reTheme.spacing
    val removeLabel = stringResource(R.string.home_remove_continue)
    val timeLeft = stringResource(R.string.home_time_left, TimeFormat.formatDuration(progress.durationMs - progress.positionMs))
    Box(modifier) {
        Column(
            modifier = Modifier
                .width(ContinueWidth)
                .c0reFocusIndication(shape = shape)
                .onPreviewKeyEvent { event ->
                    val isMenuKey = event.key == Key.Menu
                    if (isMenuKey && event.type == KeyEventType.KeyUp) menuOpen = true
                    isMenuKey
                }
                .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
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
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                        .padding(spacing.s),
                )
                ProgressStrip(
                    progress = progress.fraction,
                    trackColor = Color.Black.copy(alpha = 0.45f),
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
    ChannelTile(
        name = event.channel.name,
        logoModel = event.channel.logoUrl,
        onClick = onClick,
        nowPlaying = stringResource(R.string.home_starts_at, range, program.title),
        progress = if (live) TimeFormat.progress(program.startMs, program.endMs, nowMs) else null,
        isLive = live,
        liveLabel = stringResource(R.string.home_live_badge),
        modifier = modifier.width(EventWidth),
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
