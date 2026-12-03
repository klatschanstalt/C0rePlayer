package com.c0replayer.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.ui.Texts
import com.c0replayer.desktop.ui.cancel
import com.c0replayer.desktop.ui.confirm
import com.c0replayer.desktop.ui.lockedCategories
import com.c0replayer.desktop.ui.lockedCategoriesHint
import com.c0replayer.desktop.ui.noCategories
import com.c0replayer.desktop.ui.parentalTitle
import com.c0replayer.desktop.ui.pinChange
import com.c0replayer.desktop.ui.pinCurrent
import com.c0replayer.desktop.ui.pinInvalid
import com.c0replayer.desktop.ui.pinLockedUntil
import com.c0replayer.desktop.ui.pinMismatch
import com.c0replayer.desktop.ui.pinNew
import com.c0replayer.desktop.ui.pinRemove
import com.c0replayer.desktop.ui.pinRemoved
import com.c0replayer.desktop.ui.pinRepeat
import com.c0replayer.desktop.ui.pinSaved
import com.c0replayer.desktop.ui.pinSet
import com.c0replayer.desktop.ui.pinStatusNone
import com.c0replayer.desktop.ui.pinStatusSet
import com.c0replayer.desktop.ui.pinWrong
import kotlinx.coroutines.launch

private enum class PinDialogMode { Set, Change, Remove }

private fun Texts.describe(check: PinCheck): String? = when (check) {
    PinCheck.Success, PinCheck.NoPinSet -> null
    is PinCheck.Wrong -> pinWrong(check.remainingAttempts)
    is PinCheck.LockedOut -> pinLockedUntil(formatTime(check.untilMs))
}

@Composable
fun ParentalSection(graph: AppGraph, texts: Texts) {
    val pinSet by graph.parentalControl.isPinSet.collectAsState(false)
    var mode by remember { mutableStateOf<PinDialogMode?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(texts.parentalTitle, style = MaterialTheme.typography.titleMedium)
        Text(if (pinSet) texts.pinStatusSet else texts.pinStatusNone, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (pinSet) {
                TextButton(onClick = { status = null; mode = PinDialogMode.Change }) { Text(texts.pinChange) }
                TextButton(onClick = { status = null; mode = PinDialogMode.Remove }) { Text(texts.pinRemove) }
            } else {
                TextButton(onClick = { status = null; mode = PinDialogMode.Set }) { Text(texts.pinSet) }
            }
        }
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

        Text(texts.lockedCategories, style = MaterialTheme.typography.titleSmall)
        Text(texts.lockedCategoriesHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        CategoryLocks(graph, texts.navLive, ContentKind.LIVE, texts)
        CategoryLocks(graph, texts.navMovies, ContentKind.MOVIE, texts)
        CategoryLocks(graph, texts.navSeries, ContentKind.SERIES, texts)
    }

    mode?.let { m -> PinDialog(graph, texts, m, onDismiss = { mode = null }, onDone = { status = it; mode = null }) }
}

@Composable
private fun PinDialog(graph: AppGraph, texts: Texts, mode: PinDialogMode, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val needsCurrent = mode != PinDialogMode.Set
    val needsNew = mode != PinDialogMode.Remove
    val valid = (!needsCurrent || current.length >= 4) && (!needsNew || newPin.length in 4..8)

    @Composable
    fun field(value: String, label: String, onChange: (String) -> Unit) = OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(8)) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(when (mode) { PinDialogMode.Set -> texts.pinSet; PinDialogMode.Change -> texts.pinChange; PinDialogMode.Remove -> texts.pinRemove }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (needsCurrent) field(current, texts.pinCurrent) { current = it }
                if (needsNew) {
                    field(newPin, texts.pinNew) { newPin = it }
                    field(repeat, texts.pinRepeat) { repeat = it }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                if (needsNew && newPin != repeat) {
                    error = texts.pinMismatch
                    return@TextButton
                }
                if (needsNew && newPin.length !in 4..8) {
                    error = texts.pinInvalid
                    return@TextButton
                }
                scope.launch {
                    val check = when (mode) {
                        PinDialogMode.Set -> graph.parentalControl.setPin(newPin)
                        PinDialogMode.Change -> graph.parentalControl.setPin(newPin, current)
                        PinDialogMode.Remove -> graph.parentalControl.clearPin(current)
                    }
                    val message = texts.describe(check)
                    if (message == null) onDone(if (mode == PinDialogMode.Remove) texts.pinRemoved else texts.pinSaved) else error = message
                }
            }) { Text(texts.confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(texts.cancel) } },
    )
}

@Composable
private fun CategoryLocks(graph: AppGraph, title: String, kind: ContentKind, texts: Texts) {
    val categories by remember(kind) { graph.live.categories(kind, includeHidden = true) }.collectAsState(emptyList<Category>())
    val scope = rememberCoroutineScope()
    var expanded by remember(kind) { mutableStateOf(false) }
    val lockedCount = categories.count { it.isLocked }
    TextButton(onClick = { expanded = !expanded }) {
        Text("${if (expanded) "▾" else "▸"} $title ($lockedCount/${categories.size})")
    }
    if (expanded) {
        if (categories.isEmpty()) {
            Text(texts.noCategories, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        categories.forEach { category ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = category.isLocked,
                    onCheckedChange = { locked -> scope.launch { graph.live.setCategoryLocked(category.id, locked) } },
                )
                Text(category.displayName, modifier = Modifier.weight(1f))
            }
        }
    }
}
