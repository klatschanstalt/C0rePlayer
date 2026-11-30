package com.c0replayer.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.c0replayer.core.common.time.LocalizedTimeFormat

@Composable
fun SearchRoute(onPlayChannel: (channelId: Long) -> Unit, onPlayCatchup: (channelId: Long, programId: Long) -> Unit, onOpenVod: (vodId: Long) -> Unit) {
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

    SearchScreen(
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
    )
}

@Composable
internal fun SearchScreen(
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
) {
    val focusRequester = remember { FocusRequester() }
    var initialFocusDone by rememberSaveable { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        if (!initialFocusDone) {
            focusRequester.requestFocus()
            initialFocusDone = true
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = queryText,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .focusRequester(focusRequester),
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (queryText.isNotEmpty()) {
                        IconButton(onClick = onClear) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_clear_input)) }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    onSubmit()
                    keyboard?.hide()
                    focusManager.clearFocus()
                }),
            )

            if (state.showHistory) {
                HistoryList(state.history, onHistoryEntry, onClearHistory)
            } else {
                val loading = state.status == SearchStatus.Loading
                Box(Modifier.fillMaxWidth().height(2.dp)) {
                    if (loading && state.lastResults != null) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                FilterRow(state, onSelectFilter)
                Box(Modifier.fillMaxSize()) {
                    when {
                        state.status == SearchStatus.Error -> CenteredMessage(
                            Icons.Filled.SearchOff,
                            stringResource(R.string.search_failed),
                        )
                        state.lastResults == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        state.sections.isEmpty() && !loading -> CenteredMessage(
                            Icons.Filled.SearchOff,
                            if (state.counts[SearchFilter.ALL] == 0) {
                                stringResource(R.string.search_no_results_for, state.lastResults.query)
                            } else {
                                stringResource(R.string.search_no_results_in_category)
                            },
                        )
                        else -> ResultList(state.sections, onOpen)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterRow(state: SearchUiState, onSelectFilter: (SearchFilter) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(SearchFilter.entries.toList(), key = { it.name }) { filter ->
            val count = state.counts[filter]
            FilterChip(
                selected = state.filter == filter,
                onClick = { onSelectFilter(filter) },
                label = {
                    val label = stringResource(filter.labelRes)
                    Text(if (count != null) stringResource(R.string.search_label_with_count, label, count) else label)
                },
            )
        }
    }
}

@Composable
private fun HistoryList(history: List<String>, onEntry: (String) -> Unit, onClear: () -> Unit) {
    if (history.isEmpty()) {
        CenteredMessage(
            Icons.Filled.Search,
            stringResource(R.string.search_intro),
        )
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.search_recent),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClear) { Text(stringResource(R.string.search_clear_history)) }
            }
        }
        items(history, key = { "history-$it" }) { entry ->
            ListItem(
                headlineContent = { Text(entry, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingContent = { Icon(Icons.Filled.History, contentDescription = null) },
                modifier = Modifier.clickable { onEntry(entry) },
            )
        }
    }
}

@Composable
private fun ResultList(sections: List<SearchSection>, onOpen: (SearchResult) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        sections.forEach { section ->
            item(key = "section-${section.type}") {
                Text(
                    text = stringResource(R.string.search_label_with_count, stringResource(section.type.titleRes), section.results.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                )
            }
            items(section.results, key = { "${it.type}-${it.id}" }) { result ->
                ResultRow(result, onClick = { onOpen(result) })
            }
        }
    }
}

@Composable
private fun ResultRow(result: SearchResult, onClick: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val startFormat = remember(locale) { LocalizedTimeFormat.dateTime(locale) }
    val supporting = when (result.type) {
        SearchResultType.PROGRAM -> listOfNotNull(
            result.startMs?.let { LocalizedTimeFormat.format(startFormat, it) },
            result.subtitle?.takeIf { it.isNotBlank() },
        )
        else -> listOfNotNull(result.subtitle?.takeIf { it.isNotBlank() })
    }.joinToString(" · ")
    ListItem(
        headlineContent = { Text(result.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = if (supporting.isNotEmpty()) {
            { Text(supporting, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        } else {
            null
        },
        leadingContent = { ResultImage(result) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun ResultImage(result: SearchResult) {
    val isPoster = result.type == SearchResultType.MOVIE || result.type == SearchResultType.SERIES
    val modifier = Modifier
        .size(width = if (isPoster) 40.dp else 56.dp, height = if (isPoster) 60.dp else 40.dp)
        .clip(RoundedCornerShape(6.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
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

@Composable
private fun CenteredMessage(icon: ImageVector, text: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
