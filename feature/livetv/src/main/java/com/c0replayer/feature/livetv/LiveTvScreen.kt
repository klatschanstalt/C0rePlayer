package com.c0replayer.feature.livetv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.feature.livetv.components.PinDialog
import com.c0replayer.feature.livetv.epg.EpgGrid
import com.c0replayer.feature.livetv.epg.EpgViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTvRoute(
    onPlayChannel: (Long) -> Unit,
    onPlayCatchup: (channelId: Long, programId: Long) -> Unit,
    onOpenCategoryEditor: () -> Unit,
    viewModel: LiveTvViewModel = hiltViewModel(),
    epgViewModel: EpgViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pinRequest by viewModel.pinRequest.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var details by remember { mutableStateOf<Pair<Channel, EpgProgram>?>(null) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.livetv_nav_label)) },
                    actions = {
                        if (state.unlocked && state.lockedCategoryIds.isNotEmpty()) {
                            IconButton(onClick = viewModel::lockAgain) { Icon(Icons.Filled.LockOpen, contentDescription = stringResource(R.string.livetv_lock_again)) }
                        }
                        IconButton(onClick = onOpenCategoryEditor) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.livetv_edit_categories)) }
                    },
                )
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.livetv_tab_channels)) })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.livetv_tab_guide)) })
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                0 -> ChannelList(state, viewModel::selectCategory, onPlayChannel, viewModel::toggleFavorite)
                else -> {
                    val channels by epgViewModel.channels.collectAsStateWithLifecycle()
                    val programs by epgViewModel.programs.collectAsStateWithLifecycle()
                    val reminders by epgViewModel.reminders.collectAsStateWithLifecycle()
                    val nowMs by epgViewModel.now.collectAsStateWithLifecycle()
                    if (channels.isEmpty()) {
                        EmptyHint(stringResource(R.string.livetv_no_channels))
                    } else {
                        EpgGrid(
                            channels = channels,
                            programs = programs,
                            reminders = reminders,
                            timelineStartMs = epgViewModel.timelineStartMs,
                            timelineEndMs = epgViewModel.timelineEndMs,
                            nowMs = nowMs,
                            onViewportChanged = epgViewModel::onViewportChanged,
                            onProgramClick = { channel, program ->
                                val now = epgViewModel.currentTimeMs()
                                when {
                                    program.isAiringAt(now) -> onPlayChannel(channel.id)
                                    else -> details = channel to program
                                }
                            },
                            onProgramLongClick = { channel, program -> details = channel to program },
                            onChannelClick = { onPlayChannel(it.id) },
                        )
                    }
                }
            }
        }
    }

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

@Composable
private fun ChannelList(
    state: LiveTvUiState,
    onSelectCategory: (com.c0replayer.core.model.Category?) -> Unit,
    onPlay: (Long) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "fav") {
                FilterChip(
                    selected = state.selectedCategoryId == FAVORITES_CATEGORY_ID,
                    onClick = { onSelectCategory(null) },
                    label = { Text(stringResource(R.string.livetv_favorites)) },
                    leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
            items(state.categories, key = { it.id }) { category ->
                FilterChip(
                    selected = state.selectedCategoryId == category.id,
                    onClick = { onSelectCategory(category) },
                    label = { Text(category.displayName) },
                    leadingIcon = if (category.isLocked) {
                        { Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.livetv_locked), modifier = Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                )
            }
        }
        when {
            state.selectionLocked -> EmptyHint(stringResource(R.string.livetv_category_locked_hint))
            state.channels.isEmpty() && state.selectedCategoryId == FAVORITES_CATEGORY_ID ->
                EmptyHint(stringResource(R.string.livetv_no_favorites))
            state.channels.isEmpty() -> EmptyHint(stringResource(R.string.livetv_category_empty))
            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(state.channels, key = { it.id }) { channel ->
                    ChannelRow(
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRow(channel: Channel, program: EpgProgram?, nowMs: Long, onClick: () -> Unit, onToggleFavorite: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onToggleFavorite)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(56.dp, 40.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (channel.logoUrl != null) {
                AsyncImage(model = channel.logoUrl, contentDescription = channel.name, contentScale = ContentScale.Fit, modifier = Modifier.padding(4.dp).fillMaxSize())
            } else {
                Text(channel.number?.toString() ?: channel.name.take(2), style = MaterialTheme.typography.labelMedium)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                listOfNotNull(channel.number?.toString(), channel.name).joinToString("  "),
                style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (program != null) {
                Text(program.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                LinearProgressIndicator(
                    progress = { TimeFormat.progress(program.startMs, program.endMs, nowMs) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        }
        IconButton(onClick = onToggleFavorite) {
            if (channel.isFavorite) {
                Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.livetv_favorite_remove), tint = MaterialTheme.colorScheme.primary)
            } else {
                Icon(Icons.Outlined.StarOutline, contentDescription = stringResource(R.string.livetv_favorite_add))
            }
        }
    }
}

@Composable
internal fun EmptyHint(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
