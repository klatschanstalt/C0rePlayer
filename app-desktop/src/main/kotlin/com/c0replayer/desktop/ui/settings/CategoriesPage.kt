package com.c0replayer.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.core.designsystem.component.GlassNavRow
import com.c0replayer.core.designsystem.component.GlassToggleRow
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.desktop.ui.confirm
import com.c0replayer.desktop.ui.noCategories
import com.c0replayer.desktop.ui.pinCurrent
import com.c0replayer.desktop.ui.pinWrong
import com.c0replayer.desktop.ui.stCategoryName
import com.c0replayer.desktop.ui.stHide
import com.c0replayer.desktop.ui.stHideLockedCategories
import com.c0replayer.desktop.ui.stLock
import com.c0replayer.desktop.ui.stManageCategoriesSummary
import com.c0replayer.desktop.ui.stMoveDown
import com.c0replayer.desktop.ui.stMoveUp
import com.c0replayer.desktop.ui.stPinNeededForLock
import com.c0replayer.desktop.ui.stPinPrompt
import com.c0replayer.desktop.ui.stRename
import com.c0replayer.desktop.ui.stLockedHiddenHint
import com.c0replayer.desktop.ui.stRelockCategories
import com.c0replayer.desktop.ui.stUnlockCategories
import kotlinx.coroutines.launch

/** Kategorien umbenennen, sortieren, ausblenden und per PIN sperren (wie `CategoryEditorViewModel` auf Android). */
@Composable
internal fun CategoriesPage(e: SettingsEnv) {
    val t = e.texts
    val pinSet by e.graph.parentalControl.isPinSet.collectAsState(false)
    val unlocked by e.graph.lockedCategoriesUnlocked.collectAsState()
    var unlockRequest by remember { mutableStateOf(false) }
    var pendingLock by remember { mutableStateOf<Pair<Category, Boolean>?>(null) }

    SettingsGroup(footnote = t.stManageCategoriesSummary, rows = listOf({
        GlassToggleRow(t.stHideLockedCategories, e.prefs.hideLockedCategories, { v -> e.updatePrefs { it.copy(hideLockedCategories = v) } })
    }))
    if (e.prefs.hideLockedCategories && pinSet) {
        SettingsGroup(footnote = t.stLockedHiddenHint, rows = listOf({
            GlassNavRow(
                label = if (unlocked) t.stRelockCategories else t.stUnlockCategories,
                icon = C0reIcons.Lock,
                onClick = { if (unlocked) e.graph.lockedCategoriesUnlocked.value = false else unlockRequest = true },
            )
        }))
    }

    val requestLock: (Category, Boolean) -> Unit = { category, locked ->
        when {
            !pinSet -> e.message(t.stPinNeededForLock)
            !unlocked -> pendingLock = category to locked
            else -> e.scope.launch { e.graph.live.setCategoryLocked(category.id, locked) }
        }
    }
    CategoryKind(e, t.navLive, ContentKind.LIVE, requestLock)
    CategoryKind(e, t.navMovies, ContentKind.MOVIE, requestLock)
    CategoryKind(e, t.navSeries, ContentKind.SERIES, requestLock)

    if (unlockRequest) {
        PinGate(e, onDismiss = { unlockRequest = false }) {
            e.graph.lockedCategoriesUnlocked.value = true
            unlockRequest = false
        }
    }
    pendingLock?.let { (category, locked) ->
        PinGate(e, onDismiss = { pendingLock = null }) {
            e.graph.lockedCategoriesUnlocked.value = true
            pendingLock = null
            e.scope.launch { e.graph.live.setCategoryLocked(category.id, locked) }
        }
    }
}

@Composable
private fun CategoryKind(e: SettingsEnv, title: String, kind: ContentKind, requestLock: (Category, Boolean) -> Unit) {
    val t = e.texts
    val categories by remember(kind) { e.graph.live.categories(kind, includeHidden = true) }.collectAsState(emptyList<Category>())
    var renaming by remember(kind) { mutableStateOf<Category?>(null) }

    fun move(index: Int, delta: Int) {
        val target = index + delta
        if (target !in categories.indices) return
        val ids = categories.map { it.id }.toMutableList()
        ids.add(target, ids.removeAt(index))
        e.scope.launch { e.graph.live.reorderCategories(ids) }
    }

    SettingsGroup(title = title, rows = if (categories.isEmpty()) {
        listOf({ InfoText(t.noCategories) })
    } else {
        categories.mapIndexed { index, category ->
            @Composable {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = C0reTheme.spacing.l, vertical = C0reTheme.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(category.displayName, style = MaterialTheme.typography.bodyLarge)
                        if (category.customName != null) {
                            Text(category.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    TextButton(onClick = { renaming = category }) { Text(t.stRename) }
                    TextButton(enabled = index > 0, onClick = { move(index, -1) }) { Text("▲") }
                    TextButton(enabled = index < categories.lastIndex, onClick = { move(index, 1) }) { Text("▼") }
                    Checkbox(
                        checked = category.isHidden,
                        onCheckedChange = { v -> e.scope.launch { e.graph.live.setCategoryHidden(category.id, v) } },
                    )
                    Text(t.stHide, style = MaterialTheme.typography.bodySmall)
                    Checkbox(checked = category.isLocked, onCheckedChange = { v -> requestLock(category, v) })
                    Text(t.stLock, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    })

    renaming?.let { category ->
        var name by remember(category.id) { mutableStateOf(category.displayName) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(t.stRename) },
            text = { OutlinedTextField(name, { name = it }, label = { Text(t.stCategoryName) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val newName = name.takeIf { it != category.name }
                    e.scope.launch { e.graph.live.renameCategory(category.id, newName) }
                    renaming = null
                }) { Text(t.confirm) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(t.cancel) } },
        )
    }
}

@Composable
private fun PinGate(e: SettingsEnv, onDismiss: () -> Unit, onUnlocked: () -> Unit) {
    val t = e.texts
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t.stPinPrompt) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                OutlinedTextField(
                    pin, { pin = it.filter(Char::isDigit).take(8) },
                    label = { Text(t.pinCurrent) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = pin.length >= 4, onClick = {
                e.scope.launch {
                    when (val r = e.graph.parentalControl.verify(pin)) {
                        PinCheck.Success -> onUnlocked()
                        is PinCheck.Wrong -> error = t.pinWrong(r.remainingAttempts)
                        else -> error = t.stPinPrompt
                    }
                }
            }) { Text(t.confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t.cancel) } },
    )
}
