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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

    LaunchedEffect(state.lastRejection) {
        state.lastRejection?.let { snackbar.showSnackbar("$it – Hardware-Decoder-Schutz aktiv") }
    }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }

    BackHandler {
        if (pickerSlot != null) pickerSlot = null else onBack()
    }

    Scaffold(
        containerColor = Color.Black,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Multi-View (${state.activeCount}/${MultiViewPlanner.MAX_SLOTS})") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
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
    val shape = RoundedCornerShape(8.dp)
    val borderColor = if (slot != null && hasAudioFocus) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.15f)
    Box(
        modifier
            .clip(shape)
            .background(Color(0xFF111111))
            .border(BorderStroke(if (slot != null && hasAudioFocus) 3.dp else 1.dp, borderColor), shape)
            .clickable { if (slot != null) onFocus() else onAdd() },
        contentAlignment = Alignment.Center,
    ) {
        when {
            isOpening -> CircularProgressIndicator(color = Color.White)
            slot == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Add, contentDescription = "Sender zu Kachel ${index + 1} hinzufügen", tint = Color.White, modifier = Modifier.size(40.dp))
                Text("Sender hinzufügen", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium)
            }
            else -> {
                SlotPlayerView(slot.player, Modifier.fillMaxSize())
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasAudioFocus) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Ton aktiv", tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                    }
                    Text(
                        slot.title,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Kachel schließen", tint = Color.White)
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text("Sender wählen", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Sender suchen") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            if (channels.isEmpty()) {
                Text(
                    if (query.isBlank()) "Keine Sender vorhanden. Füge in den Einstellungen eine Quelle hinzu." else "Keine Treffer",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
                    items(channels, key = { it.id }) { channel ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(channel) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(shape = RoundedCornerShape(6.dp), color = Color.White.copy(alpha = 0.08f), modifier = Modifier.size(48.dp, 32.dp)) {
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
