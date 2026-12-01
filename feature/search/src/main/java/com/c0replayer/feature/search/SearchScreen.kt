package com.c0replayer.feature.search

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import com.c0replayer.core.designsystem.layout.horizontalPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.AmbientBackground
import com.c0replayer.core.designsystem.component.ErrorState
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.component.pressScale
import com.c0replayer.core.designsystem.glass.glassHighlight
import com.c0replayer.core.designsystem.component.SkeletonBox
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import java.time.format.DateTimeFormatter

@Composable
fun SearchRoute(onPlayChannel: (channelId: Long) -> Unit, onPlayCatchup: (channelId: Long, programId: Long) -> Unit, onOpenVod: (vodId: Long) -> Unit, onBack: (() -> Unit)? = null) {
    val viewModel: SearchViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val queryText by viewModel.queryText.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SearchEvent.PlayChannel -> onPlayChannel(event.channelId)
                is SearchEvent.PlayCatchup -> onPlayCatchup(event.channelId, event.programId)
                is SearchEvent.OpenVod -> onOpenVod(event.vodId)
                is SearchEvent.Message -> snackbarHostState.showSnackbar(event.text.resolve(resources))
            }
        }
    }

    SearchContent(
        state = state,
        queryText = queryText,
        snackbarHostState = snackbarHostState,
        onQueryChange = viewModel::onQueryChange,
        onClear = viewModel::clearQuery,
        onSubmit = viewModel::submit,
        onSelectFilter = viewModel::selectFilter,
        onOpen = viewModel::open,
        onHistoryEntry = viewModel::useHistoryEntry,
        onClearHistory = viewModel::clearHistory,
        onRetry = viewModel::retry,
        onBack = onBack,
    )
}

/**
 * Zustandslose Suche (testbar mit Fake-State). Das Suchfeld erhält beim ersten Öffnen den Fokus
 * ([autoFocusSearchField]; in Screenshot-Tests aus, damit kein blinkender Cursor das Rendern blockiert).
 */
@Composable
internal fun SearchContent(
    state: SearchUiState,
    queryText: String,
    snackbarHostState: SnackbarHostState,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    onSelectFilter: (SearchFilter) -> Unit,
    onOpen: (SearchResult) -> Unit,
    onHistoryEntry: (String) -> Unit,
    onClearHistory: () -> Unit,
    onRetry: () -> Unit,
    autoFocusSearchField: Boolean = true,
    onBack: (() -> Unit)? = null,
) {
    val focusRequester = remember { FocusRequester() }
    var initialFocusDone by rememberSaveable { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val spacing = C0reTheme.spacing

    LaunchedEffect(Unit) {
        if (autoFocusSearchField && !initialFocusDone) {
            initialFocusDone = runCatching { focusRequester.requestFocus() }.isSuccess
        }
    }

    AmbientBackground(Modifier.fillMaxSize()) {
    Scaffold(containerColor = Color.Transparent, snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .horizontalPadding(padding)
                // Suchfeld und Filter sind fixiert und tragen das obere Padding; das untere geht an die Listen.
                .padding(top = padding.calculateTopPadding()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier
                    .widthIn(max = ContentMaxWidth)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.l, vertical = spacing.m),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                if (onBack != null) {
                    GlassIconButton(
                        icon = C0reIcons.Back,
                        contentDescription = stringResource(R.string.search_back),
                        onClick = onBack,
                    )
                }
                GlassTextField(
                    value = queryText,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .widthIn(max = ContentMaxWidth)
                        .fillMaxWidth()
                        .padding(horizontal = spacing.l, vertical = spacing.m)
                        .focusRequester(focusRequester),
                    placeholder = stringResource(R.string.search_placeholder),
                    leadingIcon = Icons.Filled.Search,
                    trailingContent = if (queryText.isNotEmpty()) {
                        {
                            IconButton(onClick = onClear, modifier = Modifier.c0reFocusIndication(shape = CircleShape)) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_clear_input))
                            }
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onImeAction = {
                        onSubmit()
                        keyboard?.hide()
                        focusManager.clearFocus()
                    },
                )
            }

            val status = SearchContentStatuses.of(state)
            if (status != SearchContentStatus.INTRO && status != SearchContentStatus.HISTORY) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                ) {
                    // Nachladen bei vorhandenen Treffern: dezente Leiste statt Platzhalter, damit nichts springt.
                    if (state.status == SearchStatus.Loading && status == SearchContentStatus.RESULTS) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
                FilterRow(state, onSelectFilter)
            }
            val bottomPadding = padding.calculateBottomPadding()
            val scrollsList = status == SearchContentStatus.HISTORY || status == SearchContentStatus.RESULTS
            Box(
                Modifier.fillMaxSize().padding(bottom = if (scrollsList) 0.dp else bottomPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                when (status) {
                    SearchContentStatus.INTRO -> CenteredState {
                        EmptyState(
                            icon = Icons.Filled.Search,
                            title = stringResource(R.string.search_intro_title),
                            message = stringResource(R.string.search_intro),
                        )
                    }
                    SearchContentStatus.HISTORY -> HistoryList(state.history, onHistoryEntry, onClearHistory, bottomPadding = bottomPadding)
                    SearchContentStatus.LOADING -> ResultSkeleton()
                    SearchContentStatus.ERROR -> CenteredState {
                        ErrorState(message = stringResource(R.string.search_failed), onRetry = onRetry)
                    }
                    SearchContentStatus.NO_RESULTS -> CenteredState {
                        EmptyState(
                            icon = Icons.Filled.SearchOff,
                            title = stringResource(R.string.search_no_results_title),
                            message = stringResource(R.string.search_no_results_for, state.lastResults?.query.orEmpty()),
                        )
                    }
                    SearchContentStatus.NO_RESULTS_IN_FILTER -> CenteredState {
                        EmptyState(
                            icon = Icons.Filled.SearchOff,
                            title = stringResource(R.string.search_no_results_title),
                            message = stringResource(R.string.search_no_results_in_category),
                        )
                    }
                    SearchContentStatus.RESULTS -> ResultList(state.sections, onOpen, bottomPadding = bottomPadding)
                }
            }
        }
    }
    }
}

/** Maximale Breite von Suchfeld und Listen (Lesbarkeit auf Tablets/TV). */
private val ContentMaxWidth = 840.dp

/** Mindesthöhe einer Listenzeile (Touch-Ziel ≥ 48 dp, wächst mit der Schriftgröße). */
private val RowMinHeight = 56.dp
private val ResultTile = 56.dp

@Composable
private fun FilterRow(state: SearchUiState, onSelectFilter: (SearchFilter) -> Unit) {
    val spacing = C0reTheme.spacing
    LazyRow(
        modifier = Modifier.widthIn(max = ContentMaxWidth),
        contentPadding = PaddingValues(horizontal = spacing.l, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        items(SearchFilter.entries.toList(), key = { it.name }, contentType = { "SearchScreen-filter" }) { filter ->
            val count = state.counts[filter]
            val label = stringResource(filter.labelRes)
            GlassChip(
                selected = state.filter == filter,
                onClick = { onSelectFilter(filter) },
                label = if (count != null) stringResource(R.string.search_label_with_count, label, count) else label,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryList(
    history: List<String>,
    onEntry: (String) -> Unit,
    onClear: () -> Unit,
    bottomPadding: Dp = 0.dp,
) {
    val spacing = C0reTheme.spacing
    LazyColumn(
        modifier = Modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxSize(),
        contentPadding = PaddingValues(
            start = spacing.l,
            top = spacing.s,
            end = spacing.l,
            bottom = spacing.s + bottomPadding,
        ),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.search_recent),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                GlassButton(onClick = onClear, style = GlassButtonStyle.Secondary) {
                    Text(stringResource(R.string.search_clear_history))
                }
            }
        }
        item(key = "history-chips") {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.s, vertical = spacing.s),
                horizontalArrangement = Arrangement.spacedBy(spacing.s),
                verticalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                history.forEach { entry ->
                    val description = stringResource(R.string.search_history_entry, entry)
                    GlassChip(
                        selected = false,
                        onClick = { onEntry(entry) },
                        label = entry,
                        leadingIcon = Icons.Filled.History,
                        modifier = Modifier.semantics { contentDescription = description },
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultList(sections: List<SearchSection>, onOpen: (SearchResult) -> Unit, bottomPadding: Dp = 0.dp) {
    val spacing = C0reTheme.spacing
    // Formatter einmal pro Locale statt pro Zeile.
    val locale = LocalConfiguration.current.locales[0]
    val startFormat = remember(locale) { LocalizedTimeFormat.dateTime(locale) }
    LazyColumn(
        modifier = Modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxSize(),
        contentPadding = PaddingValues(start = spacing.l, end = spacing.l, bottom = spacing.xl + bottomPadding),
    ) {
        sections.forEach { section ->
            item(key = "section-${section.type}", contentType = "header") {
                Text(
                    text = stringResource(R.string.search_label_with_count, stringResource(section.type.titleRes), section.results.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(start = spacing.s, end = spacing.s, top = spacing.l, bottom = spacing.xs)
                        .semantics { heading() },
                )
            }
            itemsIndexed(section.results, key = { _, it -> "${it.type}-${it.id}" }, contentType = { _, _ -> "result" }) { index, result ->
                val first = index == 0
                val last = index == section.results.lastIndex
                val base = MaterialTheme.shapes.large
                val zero = CornerSize(0.dp)
                val shape = base.copy(
                    topStart = if (first) base.topStart else zero,
                    topEnd = if (first) base.topEnd else zero,
                    bottomStart = if (last) base.bottomStart else zero,
                    bottomEnd = if (last) base.bottomEnd else zero,
                )
                val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
                val cardColor = if (light) {
                    lerp(MaterialTheme.colorScheme.surfaceContainer, C0reBrand.Ice, 0.5f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f)
                }
                Column(
                    Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .padding(bottom = if (last) spacing.s else 0.dp)
                        .clip(shape)
                        .background(cardColor)
                        .then(if (light) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape) else Modifier)
                        .glassHighlight(shape, edgeAlpha = 0.25f),
                ) {
                    ResultRow(result, startFormat, shape = shape, onClick = { onOpen(result) })
                    if (!last) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = ResultTile + spacing.s + spacing.l + spacing.s),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(result: SearchResult, startFormat: DateTimeFormatter, shape: Shape, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val supporting = when (result.type) {
        SearchResultType.PROGRAM -> listOfNotNull(
            result.startMs?.let { LocalizedTimeFormat.format(startFormat, it) },
            result.subtitle?.takeIf { it.isNotBlank() },
        )
        else -> listOfNotNull(result.subtitle?.takeIf { it.isNotBlank() })
    }.joinToString(" · ")
    ClickableRow(onClick = onClick, shape = shape, modifier = modifier) {
        ResultImage(result)
        Column(Modifier.weight(1f)) {
            Text(
                result.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting.isNotEmpty()) {
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = if (result.type == SearchResultType.CHANNEL || result.type == SearchResultType.MOVIE) Icons.Filled.PlayArrow else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * Listenzeile statt `ListItem`: eigene Fokusanzeige für D-Pad/TV, Mindesthöhe statt fester Höhe,
 * zusammengeführte Semantik (eine Ansage pro Zeile).
 */
@Composable
private fun ClickableRow(
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val spacing = C0reTheme.spacing
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .pressScale(interaction)
            .c0reFocusIndication(shape = shape, focusedScale = 1f)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = spacing.s, vertical = spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.l),
        content = content,
    )
}

@Composable
private fun ResultImage(result: SearchResult) {
    val isPoster = result.type == SearchResultType.MOVIE || result.type == SearchResultType.SERIES
    val modifier = Modifier
        .size(ResultTile)
        .clip(MaterialTheme.shapes.small)
        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    Box(modifier, contentAlignment = Alignment.Center) {
        Icon(
            imageVector = iconFor(result.type),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        if (!result.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = result.imageUrl,
                contentDescription = null,
                contentScale = if (isPoster) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Platzhalter-Zeilen in Form der Trefferliste statt eines Spinners. */
@Composable
private fun ResultSkeleton() {
    val spacing = C0reTheme.spacing
    val loading = stringResource(R.string.search_loading)
    Column(
        modifier = Modifier
            .widthIn(max = ContentMaxWidth)
            .fillMaxSize()
            .semantics { contentDescription = loading }
            .padding(horizontal = spacing.l, vertical = spacing.l),
        verticalArrangement = Arrangement.spacedBy(spacing.l),
    ) {
        SkeletonBox(Modifier.width(120.dp).height(16.dp))
        repeat(SKELETON_ROWS) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.l), verticalAlignment = Alignment.CenterVertically) {
                SkeletonBox(Modifier.size(ResultTile))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                    SkeletonBox(Modifier.fillMaxWidth(0.7f).height(16.dp))
                    SkeletonBox(Modifier.fillMaxWidth(0.4f).height(12.dp))
                }
            }
        }
    }
}

private const val SKELETON_ROWS = 6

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

private fun iconFor(type: SearchResultType): ImageVector = when (type) {
    SearchResultType.CHANNEL -> Icons.Filled.LiveTv
    SearchResultType.PROGRAM -> Icons.Filled.Schedule
    SearchResultType.MOVIE -> Icons.Filled.Movie
    SearchResultType.SERIES -> Icons.Filled.Tv
}

@get:StringRes
private val SearchFilter.labelRes: Int
    get() = when (this) {
        SearchFilter.ALL -> R.string.search_filter_all
        SearchFilter.CHANNELS -> R.string.search_type_channels
        SearchFilter.PROGRAMS -> R.string.search_type_programs
        SearchFilter.MOVIES -> R.string.search_type_movies
        SearchFilter.SERIES -> R.string.search_type_series
    }

@get:StringRes
private val SearchResultType.titleRes: Int
    get() = when (this) {
        SearchResultType.CHANNEL -> R.string.search_type_channels
        SearchResultType.PROGRAM -> R.string.search_type_programs
        SearchResultType.MOVIE -> R.string.search_type_movies
        SearchResultType.SERIES -> R.string.search_type_series
    }
