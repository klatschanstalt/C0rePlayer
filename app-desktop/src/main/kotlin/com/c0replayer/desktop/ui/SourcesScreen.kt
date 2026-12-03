package com.c0replayer.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.data.sync.SourceSessions
import com.c0replayer.core.data.sync.SyncPhase
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import com.c0replayer.desktop.app.AndroidStrings
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DesktopSync
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Eingaben des Quellen-Dialogs (wie `SourceDraft` auf Android). */
data class SourceDraft(
    val id: Long = 0,
    val type: SourceType = SourceType.M3U,
    val name: String = "",
    val url: String = "",
    val username: String = "",
    val secret: String = "",
    val epgUrl: String = "",
    val userAgent: String = "",
) {
    val requiresUsername: Boolean get() = type in setOf(SourceType.XTREAM, SourceType.JELLYFIN, SourceType.EMBY)
    val requiresSecret: Boolean get() = type in setOf(SourceType.XTREAM, SourceType.PLEX, SourceType.JELLYFIN, SourceType.EMBY)
    val isValid: Boolean
        get() = name.isNotBlank() && url.isNotBlank() && (!requiresUsername || username.isNotBlank()) &&
            (!requiresSecret || secret.isNotBlank() || id != 0L)
}

@Composable
fun SourcesScreen(graph: AppGraph, sync: DesktopSync, texts: Texts, dataStrings: AndroidStrings) {
    val sources by remember { graph.sources.sources() }.collectAsState(emptyList())
    val status by graph.sync.status.collectAsState()
    var editing by remember { mutableStateOf<SourceDraft?>(null) }
    var deleting by remember { mutableStateOf<SourceConfig?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(texts.navSources, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            Button(onClick = { editing = SourceDraft() }) { Text("+ ${texts.addSource}") }
        }
        SyncStatusBanner(status, sources, texts, dataStrings)
        if (sources.isEmpty()) EmptyHint(texts.emptyNoSources)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sources, key = { it.id }) { source ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(source.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${source.type.label()}  ·  " + (source.lastSyncedAt?.let { "${texts.lastSynced} ${dateTime(it)}" } ?: texts.neverSynced),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(onClick = { sync.syncNow(source.id) }, enabled = status !is SyncStatus.Running) { Text(texts.syncNow) }
                        OutlinedButton(onClick = {
                            scope.launch {
                                val full = graph.sourceSecrets.full(source)
                                editing = SourceDraft(
                                    id = source.id, type = source.type, name = source.name, url = full.url,
                                    username = source.username.orEmpty(), epgUrl = full.epgUrl.orEmpty(),
                                    userAgent = source.userAgent.orEmpty(),
                                )
                            }
                        }) { Text(texts.editSource) }
                        TextButton(onClick = { deleting = source }) { Text(texts.delete, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }

    editing?.let { draft ->
        SourceDialog(
            initial = draft,
            graph = graph,
            texts = texts,
            onDismiss = { editing = null },
            onSave = { result ->
                editing = null
                scope.launch {
                    val id = saveSource(graph, result, sources.size)
                    sync.syncNow(id)
                }
            },
        )
    }
    deleting?.let { source ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(source.name) },
            text = { Text(texts.deleteConfirm) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch {
                        graph.sources.delete(source.id)
                        withContext(Dispatchers.IO) { graph.database.epgDao().deleteStale(source.id, syncToken = Long.MIN_VALUE) }
                        graph.secureStorage.setCredentials(source.id, null)
                    }
                }) { Text(texts.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(texts.cancel) } },
        )
    }
}

/** Speichert wie `SettingsViewModel.saveSource` auf Android: geschützte URLs über [SourceSecrets], Zugangsdaten verschlüsselt. */
private suspend fun saveSource(graph: AppGraph, draft: SourceDraft, count: Int): Long {
    val existing = if (draft.id != 0L) graph.sources.get(draft.id) else null
    val config = SourceConfig(
        id = draft.id,
        name = draft.name.trim(),
        type = draft.type,
        url = draft.url.trim(),
        username = draft.username.trim().ifEmpty { null },
        epgUrl = draft.epgUrl.trim().ifEmpty { null },
        userAgent = draft.userAgent.trim().ifEmpty { null },
        sortOrder = existing?.sortOrder ?: count,
        lastSyncedAt = existing?.lastSyncedAt,
        createdAt = existing?.createdAt ?: graph.clock.nowMs(),
    )
    val id = if (existing != null) {
        graph.sourceSecrets.update(config)
        existing.id
    } else {
        graph.sourceSecrets.add(config)
    }
    if (draft.secret.isNotBlank()) {
        val creds = when (draft.type) {
            SourceType.PLEX -> SourceCredentials(accessToken = draft.secret.trim(), userId = SourceSessions.deviceId(config.copy(id = id)))
            else -> SourceCredentials(password = draft.secret)
        }
        graph.secureStorage.setCredentials(id, creds)
    }
    return id
}

@Composable
private fun SourceDialog(
    initial: SourceDraft,
    graph: AppGraph,
    texts: Texts,
    onDismiss: () -> Unit,
    onSave: (SourceDraft) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) texts.addSource else texts.editSource) },
        text = {
            Column(Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (initial.id == 0L) {
                    Text(texts.sourceType, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SourceType.entries.forEach { type ->
                            FilterChip(selected = draft.type == type, onClick = { draft = draft.copy(type = type) }, label = { Text(type.label()) })
                        }
                    }
                }
                Field(texts.sourceName, draft.name) { draft = draft.copy(name = it) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(
                        if (draft.type == SourceType.M3U) texts.sourceUrl else texts.sourceUrlServer,
                        draft.url,
                        Modifier.weight(1f),
                    ) { draft = draft.copy(url = it) }
                    if (draft.type == SourceType.M3U) {
                        OutlinedButton(onClick = { chooseFile()?.let { draft = draft.copy(url = it.toURI().toString(), name = draft.name.ifBlank { it.nameWithoutExtension }) } }) {
                            Text(texts.chooseFile)
                        }
                    }
                }
                if (draft.requiresUsername) Field(texts.username, draft.username) { draft = draft.copy(username = it) }
                if (draft.requiresSecret) {
                    Field(
                        if (draft.type == SourceType.PLEX) texts.plexToken else texts.password,
                        draft.secret,
                        secret = true,
                        supporting = if (initial.id != 0L) texts.passwordKept else null,
                    ) { draft = draft.copy(secret = it) }
                }
                if (draft.type == SourceType.M3U || draft.type == SourceType.XTREAM) {
                    Field(texts.epgUrl, draft.epgUrl) { draft = draft.copy(epgUrl = it) }
                    Field(texts.userAgent, draft.userAgent) { draft = draft.copy(userAgent = it) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        enabled = !testing && draft.url.isNotBlank(),
                        onClick = {
                            testing = true
                            testResult = null
                            scope.launch {
                                val result = runCatching {
                                    graph.connectionTester.test(draft.type, draft.url.trim(), draft.username.trim(), draft.secret)
                                }.getOrNull()
                                testResult = when (result) {
                                    is AppResult.Success -> texts.connectionOk
                                    is AppResult.Error -> "${texts.connectionFailed}: ${result.error.message}"
                                    null -> texts.connectionFailed
                                }
                                testing = false
                            }
                        },
                    ) { Text(texts.testConnection) }
                    if (testing) LinearProgressIndicator(Modifier.width(120.dp))
                    testResult?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(draft) }, enabled = draft.isValid) { Text(texts.save) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(texts.cancel) } },
    )
}

@Composable
private fun Field(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    secret: Boolean = false,
    supporting: String? = null,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        supportingText = supporting?.let { { Text(it) } },
        modifier = modifier,
    )
}

@Composable
private fun SyncStatusBanner(status: SyncStatus, sources: List<SourceConfig>, texts: Texts, strings: AndroidStrings) {
    val name = { id: Long -> sources.firstOrNull { it.id == id }?.name.orEmpty() }
    when (status) {
        SyncStatus.Idle -> Unit
        is SyncStatus.Running -> Column {
            Text(texts.syncRunning(status.sourceName, status.phase.label(texts)) + if (status.processed > 0) " (${status.processed})" else "")
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
        }
        is SyncStatus.Finished -> Text(
            "${name(status.sourceId)}: " + texts.syncDone(status.report.channels, status.report.movies, status.report.series, status.report.programs),
            color = MaterialTheme.colorScheme.primary,
        )
        is SyncStatus.Failed -> {
            val message = if (status.kind.usesDetail) strings.get(status.kind.messageRes(), status.detail.orEmpty()) else strings.get(status.kind.messageRes())
            Text("${name(status.sourceId)}: $message", color = MaterialTheme.colorScheme.error)
        }
    }
}

private fun SyncPhase.label(texts: Texts) = when (this) {
    SyncPhase.CONNECTING -> texts.phaseConnecting
    SyncPhase.CHANNELS -> texts.phaseChannels
    SyncPhase.MOVIES -> texts.phaseMovies
    SyncPhase.SERIES -> texts.phaseSeries
    SyncPhase.EPG -> texts.phaseEpg
    SyncPhase.CLEANUP -> texts.phaseCleanup
}

fun SourceType.label(): String = when (this) {
    SourceType.M3U -> "M3U"
    SourceType.XTREAM -> "Xtream"
    SourceType.PLEX -> "Plex"
    SourceType.JELLYFIN -> "Jellyfin"
    SourceType.EMBY -> "Emby"
    SourceType.STREMIO -> "Stremio"
}

private fun chooseFile(): File? {
    val dialog = FileDialog(null as Frame?, "M3U", FileDialog.LOAD)
    dialog.setFilenameFilter { _, name -> name.lowercase().let { it.endsWith(".m3u") || it.endsWith(".m3u8") || it.endsWith(".txt") || it.endsWith(".gz") } }
    dialog.isVisible = true
    return dialog.files.firstOrNull()
}

private fun dateTime(ms: Long): String = java.time.format.DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.SHORT)
    .format(java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()))
