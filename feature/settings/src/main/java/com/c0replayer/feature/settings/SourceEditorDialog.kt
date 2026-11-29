package com.c0replayer.feature.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.c0replayer.core.model.SourceType

internal fun SourceType.label(): String = when (this) {
    SourceType.M3U -> "M3U-Playlist"
    SourceType.XTREAM -> "Xtream Codes"
    SourceType.PLEX -> "Plex"
    SourceType.JELLYFIN -> "Jellyfin"
    SourceType.EMBY -> "Emby"
    SourceType.STREMIO -> "Stremio-Addon"
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SourceEditorDialog(
    initial: SourceDraft,
    testing: Boolean,
    onTest: (SourceDraft) -> Unit,
    onSave: (SourceDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    var offsetText by remember { mutableStateOf(initial.epgOffsetMinutes.toString()) }
    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            draft = draft.copy(url = uri.toString(), name = draft.name.ifBlank { uri.lastPathSegment?.substringAfterLast('/').orEmpty() })
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (initial.id == 0L) "Quelle hinzufügen" else "Quelle bearbeiten") },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Schließen") } },
                    actions = { TextButton(onClick = { onSave(draft) }, enabled = draft.isValid) { Text("Speichern") } },
                )
            },
        ) { padding ->
            Column(
                Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (initial.id == 0L) {
                    Text("Typ", style = MaterialTheme.typography.labelLarge)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SourceType.entries.forEach { type ->
                            FilterChip(selected = draft.type == type, onClick = { draft = draft.copy(type = type) }, label = { Text(type.label()) })
                        }
                    }
                }
                OutlinedTextField(draft.name, { draft = draft.copy(name = it) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                val urlLabel = when (draft.type) {
                    SourceType.M3U -> "Playlist-URL oder Datei"
                    SourceType.XTREAM -> "Server-URL (z. B. http://host:port)"
                    SourceType.STREMIO -> "Manifest-URL (…/manifest.json)"
                    else -> "Server-URL"
                }
                Row {
                    OutlinedTextField(
                        draft.url, { draft = draft.copy(url = it) }, label = { Text(urlLabel) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.weight(1f),
                    )
                    if (draft.type == SourceType.M3U) {
                        IconButton(onClick = { filePicker.launch(arrayOf("*/*")) }, modifier = Modifier.padding(top = 8.dp)) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = "Lokale Datei wählen")
                        }
                    }
                }
                if (draft.requiresUsername) {
                    OutlinedTextField(draft.username, { draft = draft.copy(username = it) }, label = { Text("Benutzername") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if (draft.requiresSecret) {
                    OutlinedTextField(
                        draft.secret, { draft = draft.copy(secret = it) },
                        label = { Text(if (draft.type == SourceType.PLEX) "X-Plex-Token" else "Passwort") },
                        placeholder = { if (initial.id != 0L) Text("Unverändert lassen") },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (draft.type in setOf(SourceType.M3U, SourceType.XTREAM, SourceType.JELLYFIN, SourceType.EMBY)) {
                    OutlinedTextField(
                        draft.epgUrl, { draft = draft.copy(epgUrl = it) },
                        label = { Text("EPG-URL (XMLTV, optional)") },
                        supportingText = { Text("Leer lassen, um die EPG-Adresse aus der Playlist bzw. vom Xtream-Server zu nutzen.") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        offsetText,
                        { value ->
                            if (value.isEmpty() || value == "-" || value.toIntOrNull() != null) {
                                offsetText = value
                                draft = draft.copy(epgOffsetMinutes = value.toIntOrNull()?.coerceIn(-720, 720) ?: 0)
                            }
                        },
                        label = { Text("EPG-Zeitversatz (Minuten)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (draft.type in setOf(SourceType.M3U, SourceType.XTREAM)) {
                    OutlinedTextField(draft.userAgent, { draft = draft.copy(userAgent = it) }, label = { Text("User-Agent (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                Text(
                    "Zugangsdaten werden ausschließlich verschlüsselt auf diesem Gerät gespeichert. C0rePlayer stellt selbst keine Inhalte bereit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { onTest(draft) }, enabled = draft.url.isNotBlank() && !testing) {
                        if (testing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Verbindung testen")
                    }
                    Button(onClick = { onSave(draft) }, enabled = draft.isValid) { Text("Speichern & synchronisieren") }
                }
            }
        }
    }
}
