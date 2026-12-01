package com.c0replayer.feature.livetv.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.border
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.component.GlassIconButton
import com.c0replayer.core.designsystem.component.GlassSegmentedTabs
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.component.GlassTopBar
import com.c0replayer.core.designsystem.icons.C0reIcons
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.layout.horizontalPadding
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.haptics.rememberC0reHaptics
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.feature.livetv.R
import com.c0replayer.feature.livetv.components.PinDialog
import kotlinx.coroutines.launch

@Composable
fun CategoryEditorRoute(onBack: () -> Unit, viewModel: CategoryEditorViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pinVisible by viewModel.pinVisible.collectAsStateWithLifecycle()
    val pinResult by viewModel.pinResult.collectAsStateWithLifecycle()

    CategoryEditorContent(
        state = state,
        onBack = onBack,
        onKindChange = viewModel::setKind,
        onMove = viewModel::move,
        onReorder = viewModel::reorder,
        onRename = viewModel::rename,
        onToggleHidden = { viewModel.setHidden(it, !it.isHidden) },
        onToggleLocked = { viewModel.setLocked(it, !it.isLocked) },
    )

    if (pinVisible) {
        PinDialog(stringResource(R.string.livetv_pin_enter), pinResult, viewModel::submitPin, viewModel::dismissPin)
    }
}

/**
 * Zustandsloser Kategorien-Editor. Sortieren per Drag & Drop (langer Druck auf eine Zeile, dann ziehen) sowie
 * zugänglich über Hoch/Runter-Tasten (D-Pad, Tastatur) und Screenreader-Aktionen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryEditorContent(
    state: CategoryEditorState,
    onBack: () -> Unit,
    onKindChange: (ContentKind) -> Unit,
    onMove: (Category, Int) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onRename: (Category, String) -> Unit,
    onToggleHidden: (Category) -> Unit,
    onToggleLocked: (Category) -> Unit,
    modifier: Modifier = Modifier,
) {
    var renaming by remember { mutableStateOf<Category?>(null) }
    val iconShape = MaterialTheme.shapes.extraLarge

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = {
            Column {
                GlassTopBar(
                    title = stringResource(R.string.livetv_editor_title),
                    navigationIcon = {
                        GlassIconButton(
                            icon = C0reIcons.Back,
                            contentDescription = stringResource(R.string.livetv_back),
                            onClick = onBack,
                            modifier = Modifier.c0reFocusIndication(shape = CircleShape),
                        )
                    },
                )
                val kindLabels = ContentKind.entries.map { stringResource(it.labelRes()) }
                GlassSegmentedTabs(
                    tabs = kindLabels,
                    selected = state.kind.ordinal,
                    onSelect = { onKindChange(ContentKind.entries[it]) },
                    modifier = Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.xs),
                )
            }
        },
    ) { padding ->
        // Hinweistexte über der Liste sind fixiert und tragen das obere Padding; das untere geht an die Liste.
        Column(Modifier.horizontalPadding(padding).padding(top = padding.calculateTopPadding()).fillMaxSize()) {
            if (!state.isPinSet) {
                Text(
                    stringResource(R.string.livetv_editor_pin_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.m),
                )
            }
            if (state.categories.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding()), contentAlignment = Alignment.Center) {
                    EmptyState(
                        title = stringResource(R.string.livetv_editor_empty_title),
                        message = stringResource(R.string.livetv_editor_empty),
                        icon = Icons.Outlined.Category,
                    )
                }
            } else {
                Text(
                    stringResource(R.string.livetv_editor_drag_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.xs),
                )
                ReorderableCategoryList(
                    categories = state.categories,
                    isPinSet = state.isPinSet,
                    onMove = onMove,
                    onReorder = onReorder,
                    onRename = { renaming = it },
                    onToggleHidden = onToggleHidden,
                    onToggleLocked = onToggleLocked,
                    bottomPadding = padding.calculateBottomPadding(),
                )
            }
        }
    }

    renaming?.let { category ->
        RenameDialog(
            category = category,
            onSave = { name -> onRename(category, name); renaming = null },
            onReset = { onRename(category, category.name); renaming = null },
            onDismiss = { renaming = null },
        )
    }
}

@Composable
private fun ReorderableCategoryList(
    categories: List<Category>,
    isPinSet: Boolean,
    onMove: (Category, Int) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onRename: (Category) -> Unit,
    onToggleHidden: (Category) -> Unit,
    onToggleLocked: (Category) -> Unit,
    bottomPadding: Dp = 0.dp,
) {
    // Arbeitskopie während des Ziehens (und bis die Datenbank die neue Reihenfolge liefert). Alle in der
    // Geste gelesenen Werte liegen in stabilen State-Objekten, weil pointerInput nur mit der ID neu startet.
    var localOrder by remember { mutableStateOf<List<Category>?>(null) }
    val currentCategories by rememberUpdatedState(categories)
    val currentOnReorder by rememberUpdatedState(onReorder)
    LaunchedEffect(categories) { localOrder = null }
    val items = localOrder ?: categories
    var draggedId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptics = rememberC0reHaptics()

    fun bounds(): List<ItemBounds> = listState.layoutInfo.visibleItemsInfo.map { ItemBounds(it.index, it.offset, it.size) }

    fun workingList(): List<Category> = localOrder ?: currentCategories

    fun finishDrag() {
        if (draggedId != null) currentOnReorder(workingList().map { it.id })
        draggedId = null
        dragOffset = 0f
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = C0reTheme.spacing.s,
            top = C0reTheme.spacing.s,
            end = C0reTheme.spacing.s,
            bottom = C0reTheme.spacing.s + bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
    ) {
        itemsIndexed(items, key = { _, category -> category.id }, contentType = { _, _ -> "CategoryEditorScreen-items" }) { index, category ->
            val dragging = draggedId == category.id
            CategoryRow(
                category = category,
                canMoveUp = index > 0,
                canMoveDown = index < items.lastIndex,
                isPinSet = isPinSet,
                dragging = dragging,
                onMove = { delta -> onMove(category, delta) },
                onRename = { onRename(category) },
                onToggleHidden = { onToggleHidden(category) },
                onToggleLocked = { onToggleLocked(category) },
                modifier = Modifier
                    .then(
                        if (dragging) {
                            Modifier
                                .zIndex(1f)
                                .graphicsLayer { translationY = dragOffset }
                        } else {
                            Modifier.animateItem()
                        },
                    )
                    .pointerInput(category.id) {
                        val edge = 56.dp.toPx()
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggedId = category.id
                                dragOffset = 0f
                                haptics.longPress()
                            },
                            onDrag = drag@{ change, amount ->
                                change.consume()
                                dragOffset += amount.y
                                val visible = bounds()
                                val working = workingList()
                                val currentIndex = working.indexOfFirst { it.id == category.id }
                                val current = visible.firstOrNull { it.index == currentIndex } ?: return@drag
                                findDropTarget(current, dragOffset, visible)?.let { targetIndex ->
                                    val target = visible.first { it.index == targetIndex }
                                    dragOffset = offsetAfterSwap(dragOffset, current, target)
                                    localOrder = working.moved(current.index, targetIndex)
                                    haptics.tick()
                                }
                                // Am Rand automatisch weiterscrollen, damit auch lange Listen in einem Zug sortierbar sind.
                                val top = current.offset + dragOffset
                                val bottom = top + current.size
                                val info = listState.layoutInfo
                                val delta = when {
                                    bottom > info.viewportEndOffset - edge -> edge / 4f
                                    top < info.viewportStartOffset + edge -> -edge / 4f
                                    else -> 0f
                                }
                                if (delta != 0f) {
                                    scope.launch {
                                        val consumed = listState.scrollBy(delta)
                                        dragOffset += consumed
                                    }
                                }
                            },
                            onDragEnd = { finishDrag() },
                            onDragCancel = { finishDrag() },
                        )
                    },
            )
        }
    }
}

@Composable
private fun CategoryRow(
    category: Category,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    isPinSet: Boolean,
    dragging: Boolean,
    onMove: (Int) -> Unit,
    onRename: () -> Unit,
    onToggleHidden: () -> Unit,
    onToggleLocked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.medium
    val iconShape = MaterialTheme.shapes.extraLarge
    val moveUpLabel = stringResource(R.string.livetv_editor_move_up)
    val moveDownLabel = stringResource(R.string.livetv_editor_move_down)
    val compact = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } < 600.dp
    val container = if (dragging) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(container, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .semantics {
                customActions = buildList {
                    if (canMoveUp) add(CustomAccessibilityAction(moveUpLabel) { onMove(-1); true })
                    if (canMoveDown) add(CustomAccessibilityAction(moveDownLabel) { onMove(1); true })
                }
            }
            .padding(start = C0reTheme.spacing.s, top = C0reTheme.spacing.xxs, bottom = C0reTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.DragHandle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = C0reTheme.spacing.s).size(24.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                category.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = if (category.isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (category.customName != null) {
                Text(
                    stringResource(R.string.livetv_editor_original, category.name),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (compact) {
            Box {
                var menuOpen by remember { mutableStateOf(false) }
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.c0reFocusIndication(shape = iconShape)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.livetv_editor_more))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.livetv_editor_rename)) },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = { menuOpen = false; onRename() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(if (category.isHidden) R.string.livetv_editor_show else R.string.livetv_editor_hide)) },
                        leadingIcon = { Icon(if (category.isHidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = null) },
                        onClick = { menuOpen = false; onToggleHidden() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(if (category.isLocked) R.string.livetv_editor_unlock else R.string.livetv_editor_lock)) },
                        leadingIcon = { Icon(if (category.isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen, contentDescription = null) },
                        enabled = isPinSet,
                        onClick = { menuOpen = false; onToggleLocked() },
                    )
                }
            }
        } else {
            IconButton(onClick = { onMove(-1) }, enabled = canMoveUp, modifier = Modifier.c0reFocusIndication(shape = iconShape)) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = moveUpLabel)
            }
            IconButton(onClick = { onMove(1) }, enabled = canMoveDown, modifier = Modifier.c0reFocusIndication(shape = iconShape)) {
                Icon(Icons.Filled.ArrowDownward, contentDescription = moveDownLabel)
            }
            IconButton(onClick = onRename, modifier = Modifier.c0reFocusIndication(shape = iconShape)) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.livetv_editor_rename))
            }
            IconButton(onClick = onToggleHidden, modifier = Modifier.c0reFocusIndication(shape = iconShape)) {
                Icon(
                    if (category.isHidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = stringResource(if (category.isHidden) R.string.livetv_editor_show else R.string.livetv_editor_hide),
                )
            }
            IconButton(onClick = onToggleLocked, enabled = isPinSet, modifier = Modifier.c0reFocusIndication(shape = iconShape)) {
                Icon(
                    if (category.isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = stringResource(if (category.isLocked) R.string.livetv_editor_unlock else R.string.livetv_editor_lock),
                )
            }
        }
    }
}

/** Umbenennen: „Speichern“, eindeutiges „Abbrechen“ und – nur bei eigenem Namen – separates „Zurücksetzen“. */
@Composable
private fun RenameDialog(category: Category, onSave: (String) -> Unit, onReset: () -> Unit, onDismiss: () -> Unit) {
    var name by remember(category.id) { mutableStateOf(category.displayName) }
    GlassDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.livetv_editor_rename_title),
        confirm = {
            GlassButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.livetv_save)) }
        },
        dismiss = {
            GlassButton(onClick = onDismiss, style = GlassButtonStyle.Ghost) { Text(stringResource(R.string.livetv_cancel)) }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            GlassTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = stringResource(R.string.livetv_editor_name),
            )
            if (category.customName != null) {
                Text(
                    stringResource(R.string.livetv_editor_original, category.name),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GlassButton(onClick = onReset, style = GlassButtonStyle.Ghost) { Text(stringResource(R.string.livetv_editor_reset)) }
            }
        }
    }
}

private fun ContentKind.labelRes(): Int = when (this) {
    ContentKind.LIVE -> R.string.livetv_kind_live
    ContentKind.MOVIE -> R.string.livetv_kind_movies
    ContentKind.SERIES -> R.string.livetv_kind_series
}
