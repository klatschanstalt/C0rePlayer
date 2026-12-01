package com.c0replayer.feature.playerui.multiview

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.c0replayer.feature.playerui.R
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.animateFloatAsState
import com.c0replayer.core.designsystem.component.GlassBottomSheet
import com.c0replayer.core.designsystem.glass.glassHighlight
import com.c0replayer.core.designsystem.theme.C0reBrand
import com.c0replayer.core.designsystem.theme.OnVideoColors
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.c0replayer.core.model.Channel
import com.c0replayer.core.player.multiview.MultiViewPlanner
import com.c0replayer.core.player.multiview.MultiViewSlot

/** Bis zu 4 Live-Streams gleichzeitig; Ton kommt aus der markierten Kachel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiViewRoute(onBack: () -> Unit) {
    val viewModel: MultiViewViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val openingSlot by viewModel.openingSlot.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var pickerSlot by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(viewModel) { onDispose { viewModel.releaseAll() } }

    val resources = LocalResources.current
    LaunchedEffect(state.lastRejection) {
        // Der Ablehnungsgrund aus dem Controller ist nicht lokalisiert – angezeigt wird eine übersetzte Meldung.
        if (state.lastRejection != null) snackbar.showSnackbar(resources.getString(R.string.playerui_multiview_rejected))
    }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(it.resolve(resources)) }
    }

    BackHandler {
        if (pickerSlot != null) pickerSlot = null else onBack()
    }

    Scaffold(
        containerColor = C0reBrand.Abyss,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.playerui_multiview_title, state.activeCount, MultiViewPlanner.MAX_SLOTS)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.playerui_back)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = C0reBrand.Abyss,
                    titleContentColor = OnVideoColors.Content,
                    navigationIconContentColor = OnVideoColors.Content,
                ),
            )
        },
    ) { padding ->
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(4.dp),
        ) {
            // Breite Layouts (Querformat/Tablet) → 2x2, schmales Hochformat → 1 Spalte × 4.
            val twoColumns = maxWidth >= 600.dp || maxWidth > maxHeight
            val columns = if (twoColumns) 2 else 1
            val rows = MultiViewPlanner.MAX_SLOTS / columns
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(rows) { row ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(columns) { column ->
                            val index = row * columns + column
                            MultiViewTile(
                                index = index,
                                slot = state.slots.getOrNull(index),
                                hasAudioFocus = state.audioFocusSlot == index,
                                isOpening = openingSlot == index,
                                onFocus = { viewModel.focusAudio(index) },
                                onClose = { viewModel.close(index) },
                                onAdd = { pickerSlot = index },
                                modifier = Modifier.weight(1f).fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }

    pickerSlot?.let { slot ->
        ChannelPickerSheet(
            viewModel = viewModel,
            onPick = { channel ->
                pickerSlot = null
                viewModel.open(slot, channel)
            },
            onDismiss = { pickerSlot = null },
        )
    }
}

@Composable
private fun MultiViewTile(
    index: Int,
    slot: MultiViewSlot?,
    hasAudioFocus: Boolean,
    isOpening: Boolean,
    onFocus: () -> Unit,
    onClose: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val focused = slot != null && hasAudioFocus
    val glow by animateFloatAsState(if (focused) 1f else 0f, label = "multiViewSlotGlow")
    val borderColor = if (focused) C0reBrand.Azure else OnVideoColors.Control
    Box(
        modifier
            .clip(shape)
            .background(C0reBrand.Abyss)
            .border(BorderStroke(if (focused) 2.dp else 1.dp, borderColor), shape)
            .glassHighlight(shape = shape, glowAlpha = { glow })
            .clickable { if (slot != null) onFocus() else onAdd() },
        contentAlignment = Alignment.Center,
    ) {
        when {
            isOpening -> CircularProgressIndicator(color = OnVideoColors.Content)
            slot == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.playerui_multiview_add_to_tile, index + 1), tint = OnVideoColors.Content, modifier = Modifier.size(40.dp))
                Text(stringResource(R.string.playerui_multiview_add_channel), color = OnVideoColors.ContentSecondary, style = MaterialTheme.typography.labelMedium)
            }
            else -> {
                SlotPlayerView(slot.player, Modifier.fillMaxSize())
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .background(OnVideoColors.Scrim)
                        .padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasAudioFocus) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = stringResource(R.string.playerui_multiview_audio_active), tint = OnVideoColors.Content, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                    }
                    Text(
                        slot.title,
                        color = OnVideoColors.Content,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.playerui_multiview_close_tile), tint = OnVideoColors.Content)
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun SlotPlayerView(player: Player, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            PlayerView(context).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                keepScreenOn = true
            }
        },
        update = { view -> if (view.player !== player) view.player = player },
        onRelease = { view -> view.player = null },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelPickerSheet(viewModel: MultiViewViewModel, onPick: (Channel) -> Unit, onDismiss: () -> Unit) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))

    GlassBottomSheet(onDismiss = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.playerui_multiview_pick_channel), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.playerui_multiview_search_channel)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            if (channels.isEmpty()) {
                Text(
                    stringResource(if (query.isBlank()) R.string.playerui_multiview_no_channels else R.string.playerui_multiview_no_results),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
                    items(channels, key = { it.id }, contentType = { "MultiViewScreen-channels" }) { channel ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(channel) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(shape = RoundedCornerShape(6.dp), color = OnVideoColors.Control, modifier = Modifier.size(48.dp, 32.dp)) {
                                channel.logoUrl?.let {
                                    AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                                }
                            }
                            Spacer(Modifier.size(12.dp))
                            channel.number?.let {
                                Text("$it", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 8.dp))
                            }
                            Text(channel.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
