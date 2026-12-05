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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.data.sync.SourceSessions
import com.c0replayer.core.data.sync.SyncPhase
import com.c0replayer.core.data.sync.SyncStatus
import com.c0replayer.core.data.sync.SyncWarning
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import com.c0replayer.desktop.app.AndroidStrings
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DesktopSync
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.LinearProgressIndicator
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.component.GlassDialog
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.glass.GlassCard
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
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
    /** EPG-Zeitversatz dieser Quelle in Minuten (−720 bis 720), zusätzlich zum globalen Versatz. */
    val epgOffsetMinutes: Int = 0,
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
    var sharing by remember { mutableStateOf<SourceConfig?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().padding(C0reTheme.spacing.xl), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(texts.navSources, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            GlassButton(onClick = { editing = SourceDraft() }, leadingIcon = C0reIcons.Add) { Text(texts.addSource) }
        }
        SyncStatusBanner(status, sources, texts, dataStrings)
        if (sources.isEmpty()) {
            EmptyState(title = texts.emptyNoSources, message = "", icon = C0reIcons.Add, modifier = Modifier.fillMaxWidth())
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
            items(sources, key = { it.id }) { source ->
                GlassCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(C0reTheme.spacing.l)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                        Column(Modifier.weight(1f)) {
                            Text(source.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            SourceStatsLine(graph, source, status, texts)
                            Text(
                                "${source.type.label()}  ·  " + (source.lastSyncedAt?.let { "${texts.lastSynced} ${dateTime(it)}" } ?: texts.neverSynced),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        GlassButton(onClick = { sync.syncNow(source.id) }, enabled = status !is SyncStatus.Running, style = GlassButtonStyle.Secondary, leadingIcon = C0reIcons.Refresh) { Text(texts.syncNow) }
                        GlassButton(style = GlassButtonStyle.Secondary, leadingIcon = C0reIcons.Edit, onClick = {
                            scope.launch {
                                val full = graph.sourceSecrets.full(source)
                                editing = SourceDraft(
                                    id = source.id, type = source.type, name = source.name, url = full.url,
                                    username = source.username.orEmpty(), epgUrl = full.epgUrl.orEmpty(),
                                    userAgent = source.userAgent.orEmpty(), epgOffsetMinutes = source.epgOffsetMinutes,
                                )
                            }
                        }) { Text(texts.editSource) }
                        GlassButton(onClick = { sharing = source }, style = GlassButtonStyle.Secondary, leadingIcon = C0reIcons.Qr) { Text(texts.qrShare) }
                        GlassButton(onClick = { deleting = source }, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Delete) { Text(texts.delete) }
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
    sharing?.let { source -> SourceQrDialog(graph, source, texts) { sharing = null } }
    deleting?.let { source ->
        GlassDialog(
            onDismiss = { deleting = null },
            title = source.name,
            text = texts.deleteConfirm,
            confirm = {
                GlassButton(onClick = {
                    deleting = null
                    scope.launch {
                        graph.sources.delete(source.id)
                        withContext(Dispatchers.IO) { graph.database.epgDao().deleteStale(source.id, syncToken = Long.MIN_VALUE) }
                        graph.secureStorage.setCredentials(source.id, null)
                    }
                }) { Text(texts.delete) }
            },
            dismiss = { GlassButton(onClick = { deleting = null }, style = GlassButtonStyle.Ghost) { Text(texts.cancel) } },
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
        userAgent = com.c0replayer.core.model.UserAgents.format(com.c0replayer.core.model.UserAgents.parse(draft.userAgent)),
        epgOffsetMinutes = draft.epgOffsetMinutes.coerceIn(SourceRules.MIN_EPG_OFFSET, SourceRules.MAX_EPG_OFFSET),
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

    GlassDialog(
        onDismiss = onDismiss,
        title = if (initial.id == 0L) texts.addSource else texts.editSource,
        confirm = { GlassButton(onClick = { onSave(draft) }, enabled = draft.isValid) { Text(texts.save) } },
        dismiss = { GlassButton(onClick = onDismiss, style = GlassButtonStyle.Ghost) { Text(texts.cancel) } },
        modifier = Modifier.width(560.dp),
    ) {
        run {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                if (initial.id == 0L) {
                    Text(texts.sourceType, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
                    ) {
                        SourceType.entries.forEach { type ->
                            GlassChip(selected = draft.type == type, onClick = { draft = draft.copy(type = type) }, label = type.label())
                        }
                    }
                }
                Field(texts.sourceName, draft.name) { draft = draft.copy(name = it) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s)) {
                    Field(
                        if (draft.type == SourceType.M3U) texts.sourceUrl else texts.sourceUrlServer,
                        draft.url,
                        Modifier.weight(1f),
                    ) { draft = draft.copy(url = it) }
                    if (draft.type == SourceType.M3U) {
                        GlassButton(style = GlassButtonStyle.Secondary, onClick = { chooseFile()?.let { draft = draft.copy(url = it.toURI().toString(), name = draft.name.ifBlank { it.nameWithoutExtension }) } }) {
                            Text(texts.chooseFile)
                        }
                    }
                }
                if (CleartextWarning.isCleartext(draft.url)) {
                    Text(texts.sourceCleartextWarning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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
                    var offsetText by remember { mutableStateOf(initial.epgOffsetMinutes.toString()) }
                    Field(texts.sourceEpgOffset, offsetText) { value ->
                        if (SourceRules.isOffsetInput(value)) {
                            offsetText = value
                            draft = draft.copy(epgOffsetMinutes = SourceRules.parseOffset(value))
                        }
                    }
                    UserAgentPicker(texts, draft.userAgent, { draft = draft.copy(userAgent = it.orEmpty()) }, texts.userAgent)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.m)) {
                    GlassButton(
                        style = GlassButtonStyle.Secondary,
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
                    testResult?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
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
    GlassTextField(
        value = value,
        onValueChange = onChange,
        label = label,
        supportingText = supporting,
        secure = secret,
        modifier = modifier,
    )
}

@Composable
private fun SyncStatusBanner(status: SyncStatus, sources: List<SourceConfig>, texts: Texts, strings: AndroidStrings) {
    val name = { id: Long -> sources.firstOrNull { it.id == id }?.name.orEmpty() }
    when (status) {
        SyncStatus.Idle -> Unit
        is SyncStatus.Running -> Column {
            Text(
                texts.syncRunning(status.sourceName, status.phase.label(texts)) + if (status.processed > 0) " (${status.processed})" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = C0reTheme.spacing.xs))
        }
        is SyncStatus.Finished -> Column {
            Text(
                "${name(status.sourceId)}: " + texts.syncDone(status.report.channels, status.report.movies, status.report.series, status.report.programs),
                color = MaterialTheme.colorScheme.primary,
            )
            status.report.warnings.forEach { warning ->
                Text(warning.text(strings), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        is SyncStatus.Failed -> {
            val message = if (status.kind.usesDetail) strings.get(status.kind.messageRes(), status.detail.orEmpty()) else strings.get(status.kind.messageRes())
            Text("${name(status.sourceId)}: $message", color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Lokalisierter Text einer Sync-Warnung (gleiche Ressourcen wie Android, `feature/home/SyncMessages.kt`). */
internal fun SyncWarning.text(strings: AndroidStrings): String {
    val area = areaRes()?.let { strings.get(it) }
    val failureText = failure?.let { kind -> if (kind.usesDetail) strings.get(kind.messageRes(), detail.orEmpty()) else strings.get(kind.messageRes()) }
    val args = formatArgs(area, failureText)
    return pluralQuantity()?.let { strings.plural(messageRes(), it, *args) } ?: strings.get(messageRes(), *args)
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

/** Bestand je Quelle (Sender, Filme, Serien, Sendungen), neu gezählt nach jedem abgeschlossenen Abgleich. */
@Composable
private fun SourceStatsLine(graph: AppGraph, source: SourceConfig, status: SyncStatus, texts: Texts) {
    val stats by produceState<SourceStats?>(null, source.id, source.lastSyncedAt, status is SyncStatus.Finished) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                SourceStats(
                    channels = graph.database.channelDao().countBySource(source.id),
                    movies = graph.database.vodDao().countBySourceAndKind(source.id, ContentKind.MOVIE),
                    series = graph.database.vodDao().countBySourceAndKind(source.id, ContentKind.SERIES),
                    programs = graph.database.epgDao().countBySource(source.id),
                )
            }.getOrNull()
        }
    }
    stats?.let {
        Text(
            texts.sourceStats(it.channels, it.movies, it.series, it.programs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
