package com.c0replayer.feature.livetv.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.ContentKind
import com.c0replayer.feature.livetv.components.PinDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryEditorRoute(onBack: () -> Unit, viewModel: CategoryEditorViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pinVisible by viewModel.pinVisible.collectAsStateWithLifecycle()
    val pinResult by viewModel.pinResult.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<Category?>(null) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Kategorien verwalten") },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } },
                )
                PrimaryTabRow(selectedTabIndex = state.kind.ordinal) {
                    ContentKind.entries.forEach { kind ->
                        Tab(
                            selected = state.kind == kind,
                            onClick = { viewModel.setKind(kind) },
                            text = { Text(when (kind) { ContentKind.LIVE -> "Live"; ContentKind.MOVIE -> "Filme"; ContentKind.SERIES -> "Serien" }) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (!state.isPinSet) {
                Text(
                    "Tipp: Lege in den Einstellungen einen Kindersicherungs-PIN fest, um Kategorien sperren zu können.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(state.categories, key = { _, c -> c.id }) { index, category ->
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                category.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (category.isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            if (category.customName != null) {
                                Text("Original: ${category.name}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { viewModel.move(category, -1) }, enabled = index > 0) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Nach oben")
                        }
                        IconButton(onClick = { viewModel.move(category, 1) }, enabled = index < state.categories.lastIndex) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Nach unten")
                        }
                        IconButton(onClick = { renaming = category }) { Icon(Icons.Filled.Edit, contentDescription = "Umbenennen") }
                        IconButton(onClick = { viewModel.setHidden(category, !category.isHidden) }) {
                            Icon(
                                if (category.isHidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (category.isHidden) "Einblenden" else "Ausblenden",
                            )
                        }
                        IconButton(onClick = { viewModel.setLocked(category, !category.isLocked) }, enabled = state.isPinSet) {
                            Icon(
                                if (category.isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = if (category.isLocked) "Entsperren" else "Sperren",
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    renaming?.let { category ->
        var name by remember(category.id) { mutableStateOf(category.displayName) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Kategorie umbenennen") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Name") }) },
            confirmButton = { TextButton(onClick = { viewModel.rename(category, name); renaming = null }) { Text("Speichern") } },
            dismissButton = {
                TextButton(onClick = { viewModel.rename(category, category.name); renaming = null }) { Text("Zurücksetzen") }
            },
        )
    }

    if (pinVisible) {
        PinDialog("PIN eingeben", pinResult, viewModel::submitPin, viewModel::dismissPin)
    }
}
