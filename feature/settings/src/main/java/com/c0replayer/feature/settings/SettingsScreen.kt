package com.c0replayer.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.c0replayer.core.data.trakt.TraktLoginState
import com.c0replayer.core.datastore.SyncInterval
import com.c0replayer.core.datastore.ThemeMode
import com.c0replayer.core.model.DecoderMode
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.data.sync.SyncPhase
import com.c0replayer.core.data.sync.SyncStatus
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

private enum class DialogKind { PIN, OPEN_SUBTITLES, TRAKT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoute(
    onOpenCategoryEditor: () -> Unit,
    onOpenDownloads: () -> Unit,
    appVersion: String,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val testing by viewModel.testing.collectAsStateWithLifecycle()
    val traktLogin by viewModel.traktLogin.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<SourceDraft?>(null) }
    var deleting by remember { mutableStateOf<SourceConfig?>(null) }
    var dialog by remember { mutableStateOf<DialogKind?>(null) }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Einstellungen") }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val prefs = state.preferences
        val player = prefs.player
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp)) {
            header("Quellen")
            items(state.sources, key = { it.id }) { source ->
                SourceRow(
                    source = source,
                    status = state.syncStatus,
                    onEdit = { editing = viewModel.draftFor(source) },
                    onSync = { viewModel.sync(source.id) },
                    onDelete = { deleting = source },
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Quelle hinzufügen") },
                    supportingContent = { Text("M3U, Xtream Codes, Plex, Jellyfin, Emby oder Stremio") },
                    leadingContent = { Icon(Icons.Filled.Add, contentDescription = null) },
                    modifier = Modifier.clickable { editing = SourceDraft() },
                )
            }
            if (state.sources.size > 1) {
                item {
                    ListItem(
                        headlineContent = { Text("Alle synchronisieren") },
                        leadingContent = { Icon(Icons.Filled.Sync, contentDescription = null) },
                        modifier = Modifier.clickable { viewModel.syncAll() },
                    )
                }
            }
            item { Clickable("Kategorien verwalten", "Umbenennen, sortieren, ausblenden, sperren", onOpenCategoryEditor) }

            header("Automatischer Abgleich")
            item {
                Choice(
                    title = "Quellen & TV-Guide im Hintergrund aktualisieren",
                    options = listOf(
                        SyncInterval.OFF to "Aus",
                        SyncInterval.H6 to "Alle 6 Stunden",
                        SyncInterval.H12 to "Alle 12 Stunden",
                        SyncInterval.H24 to "Alle 24 Stunden",
                    ),
                    selected = prefs.backgroundSync,
                    onSelect = { interval -> viewModel.setBackgroundSync(interval, prefs.syncWifiOnly) },
                )
            }
            if (prefs.backgroundSync != SyncInterval.OFF) {
                item {
                    Toggle("Nur im WLAN", "Abgleich nur über nicht getaktete Verbindungen", prefs.syncWifiOnly) { v ->
                        viewModel.setBackgroundSync(prefs.backgroundSync, v)
                    }
                }
            }

            header("Wiedergabe")
            item {
                Choice(
                    title = "Decoder",
                    options = listOf(DecoderMode.HARDWARE_PREFERRED to "Hardware bevorzugt", DecoderMode.HARDWARE_ONLY to "Nur Hardware", DecoderMode.SOFTWARE_PREFERRED to "Software bevorzugt"),
                    selected = player.decoderMode,
                    onSelect = { mode -> viewModel.updatePlayer { it.copy(decoderMode = mode) } },
                )
            }
            item {
                Toggle("Smart Reconnect", "Live-Streams bei Verbindungsabbrüchen automatisch neu verbinden", player.smartReconnect) { v ->
                    viewModel.updatePlayer { it.copy(smartReconnect = v) }
                }
            }
            item {
                SliderSetting("Max. Reconnect-Versuche", player.maxReconnectAttempts.toFloat(), 1f..20f, "${player.maxReconnectAttempts}") { v ->
                    viewModel.updatePlayer { it.copy(maxReconnectAttempts = v.roundToInt()) }
                }
            }
            item {
                SliderSetting("Puffer (Sekunden)", player.minBufferMs / 1000f, 5f..60f, "${player.minBufferMs / 1000} s") { v ->
                    viewModel.updatePlayer { it.copy(minBufferMs = v.roundToInt() * 1000, maxBufferMs = maxOf(it.maxBufferMs, v.roundToInt() * 1000 + 10_000)) }
                }
            }
            item {
                SliderSetting("Spulschritt", player.seekIncrementMs / 1000f, 5f..60f, "${player.seekIncrementMs / 1000} s") { v ->
                    viewModel.updatePlayer { it.copy(seekIncrementMs = v.roundToInt() * 1000) }
                }
            }
            item {
                Toggle("Tunneling (4K HDR / Dolby Vision)", "Kann auf manchen Geräten die Bildqualität verbessern", player.tunneling) { v ->
                    viewModel.updatePlayer { it.copy(tunneling = v) }
                }
            }
            item {
                Toggle("Bild-in-Bild automatisch", "Beim Verlassen der App weiterschauen", player.autoEnterPip) { v ->
                    viewModel.updatePlayer { it.copy(autoEnterPip = v) }
                }
            }
            item {
                LanguageField("Bevorzugte Tonspur (z. B. de)", player.preferredAudioLanguage) { v ->
                    viewModel.updatePlayer { it.copy(preferredAudioLanguage = v) }
                }
            }
            item {
                LanguageField("Bevorzugte Untertitel (z. B. de)", player.preferredSubtitleLanguage) { v ->
                    viewModel.updatePlayer { it.copy(preferredSubtitleLanguage = v) }
                }
            }

            header("TV-Guide")
            item {
                SliderSetting("Globaler EPG-Zeitversatz", player.epgGlobalOffsetMinutes.toFloat(), -180f..180f, "${player.epgGlobalOffsetMinutes} min", steps = 23) { v ->
                    viewModel.updatePlayer { it.copy(epgGlobalOffsetMinutes = (v / 15f).roundToInt() * 15) }
                }
            }
            item {
                SliderSetting("EPG aufbewahren", prefs.epgDaysToKeep.toFloat(), 1f..14f, "${prefs.epgDaysToKeep} Tage") { v ->
                    viewModel.updatePreferences { it.copy(epgDaysToKeep = v.roundToInt()) }
                }
            }
            item {
                Toggle("Sendungs-Erinnerungen", "Benachrichtigung vor Beginn vorgemerkter Sendungen", prefs.remindersEnabled) { v ->
                    viewModel.updatePreferences { it.copy(remindersEnabled = v) }
                }
            }
            item {
                SliderSetting("Vorlaufzeit", prefs.reminderLeadMinutes.toFloat(), 0f..30f, "${prefs.reminderLeadMinutes} min") { v ->
                    viewModel.updatePreferences { it.copy(reminderLeadMinutes = v.roundToInt()) }
                }
            }

            header("Kindersicherung")
            item {
                Clickable(
                    if (state.isPinSet) "PIN ändern oder entfernen" else "PIN festlegen",
                    if (state.isPinSet) "Kindersicherung ist aktiv" else "Sperrt ausgewählte Kategorien",
                ) { dialog = DialogKind.PIN }
            }

            header("Dienste (optional, kostenlos)")
            item {
                Clickable(
                    "OpenSubtitles.com",
                    if (state.openSubtitlesConfigured) "Eigener API-Key hinterlegt" else "Eigenen kostenlosen API-Key eintragen",
                ) { dialog = DialogKind.OPEN_SUBTITLES }
            }
            item {
                Clickable(
                    "Trakt.tv",
                    when {
                        state.traktConnected -> "Verbunden – Fortschritt wird synchronisiert"
                        state.traktConfigured -> "App-Daten hinterlegt, noch nicht verbunden"
                        else -> "Eigene Trakt-App (Client-ID/Secret) eintragen"
                    },
                ) { dialog = DialogKind.TRAKT }
            }

            header("Darstellung")
            item {
                Choice(
                    title = "Design",
                    options = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Hell", ThemeMode.DARK to "Dunkel"),
                    selected = prefs.themeMode,
                    onSelect = { mode -> viewModel.updatePreferences { it.copy(themeMode = mode) } },
                )
            }
            item {
                Toggle("Dynamische Farben", "Farben aus dem Hintergrundbild (Android 12+)", prefs.dynamicColor) { v ->
                    viewModel.updatePreferences { it.copy(dynamicColor = v) }
                }
            }

            header("Speicher")
            item { Clickable("Offline-Downloads", "Heruntergeladene Filme und Episoden verwalten", onOpenDownloads) }
            item { Clickable("Bild-Cache leeren", "Senderlogos und Poster neu laden", viewModel::clearImageCache) }
            item { Clickable("EPG-Daten löschen", "Programmdaten werden beim nächsten Sync neu geladen", viewModel::clearEpg) }

            header("Über")
            item {
                ListItem(
                    headlineContent = { Text("C0rePlayer $appVersion") },
                    supportingContent = {
                        Text("Freie Open-Source-Software (MIT). Alle Funktionen sind kostenlos – ohne Werbung, Abo oder In-App-Käufe. C0rePlayer enthält keine Inhalte.")
                    },
                )
            }
        }
    }

    editing?.let { draft ->
        SourceEditorDialog(
            initial = draft,
            testing = testing,
            onTest = viewModel::testConnection,
            onSave = {
                viewModel.saveSource(it)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }

    deleting?.let { source ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Quelle entfernen?") },
            text = { Text("„${source.name}“ und alle zugehörigen Sender, Filme, Serien und EPG-Daten werden von diesem Gerät gelöscht.") },
            confirmButton = { TextButton(onClick = { viewModel.deleteSource(source); deleting = null }) { Text("Entfernen") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Abbrechen") } },
        )
    }

    when (dialog) {
        DialogKind.PIN -> PinSettingsDialog(
            isPinSet = state.isPinSet,
            onSave = { new, current -> viewModel.setPin(new, current); dialog = null },
            onClear = { current -> viewModel.clearPin(current); dialog = null },
            onDismiss = { dialog = null },
        )
        DialogKind.OPEN_SUBTITLES -> CredentialsDialog(
            title = "OpenSubtitles.com",
            hint = "Lege kostenlos einen Account und einen API-Consumer auf opensubtitles.com an und trage deinen eigenen Key ein. Benutzername/Passwort sind nur für Downloads nötig.",
            fields = listOf("API-Key" to true, "Benutzername (optional)" to false, "Passwort (optional)" to true),
            onSave = { values -> viewModel.saveOpenSubtitles(values[0], values[1], values[2]); dialog = null },
            onDismiss = { dialog = null },
        )
        DialogKind.TRAKT -> TraktDialog(
            connected = state.traktConnected,
            configured = state.traktConfigured,
            login = traktLogin,
            onSaveClient = viewModel::saveTraktClient,
            onConnect = viewModel::startTraktLogin,
            onDisconnect = viewModel::disconnectTrakt,
            onDismiss = { viewModel.cancelTraktLogin(); dialog = null },
        )
        null -> Unit
    }
}

private fun LazyListScope.header(title: String) {
    item(key = "header-$title") {
        Column {
            HorizontalDivider()
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp))
        }
    }
}

@Composable
private fun SourceRow(source: SourceConfig, status: SyncStatus, onEdit: () -> Unit, onSync: () -> Unit, onDelete: () -> Unit) {
    val running = status as? SyncStatus.Running
    val isRunning = running?.sourceId == source.id
    val subtitle = when {
        isRunning -> "${phaseLabel(running!!.phase)}${if (running.processed > 0) " · ${running.processed}" else ""}"
        status is SyncStatus.Failed && status.sourceId == source.id -> "Fehler: ${status.message}"
        status is SyncStatus.Finished && status.sourceId == source.id -> with(status.report) {
            listOfNotNull(
                channels.takeIf { it > 0 }?.let { "$it Sender" },
                movies.takeIf { it > 0 }?.let { "$it Filme" },
                series.takeIf { it > 0 }?.let { "$it Serien" },
                programs.takeIf { it > 0 }?.let { "$it Sendungen" },
            ).joinToString(" · ").ifEmpty { "Keine Inhalte gefunden" } + warnings.firstOrNull()?.let { "\n$it" }.orEmpty()
        }
        source.lastSyncedAt != null -> "Zuletzt synchronisiert: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(source.lastSyncedAt!!))}"
        else -> "Noch nicht synchronisiert"
    }
    Column {
        ListItem(
            headlineContent = { Text(source.name) },
            overlineContent = { Text(source.type.label()) },
            supportingContent = { Text(subtitle) },
            trailingContent = {
                Row {
                    IconButton(onClick = onSync, enabled = !isRunning) { Icon(Icons.Filled.Sync, contentDescription = "Synchronisieren") }
                    IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Entfernen") }
                }
            },
            modifier = Modifier.clickable(onClick = onEdit),
        )
        if (isRunning) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
    }
}

private fun phaseLabel(phase: SyncPhase) = when (phase) {
    SyncPhase.CONNECTING -> "Verbinde …"
    SyncPhase.CHANNELS -> "Sender werden geladen"
    SyncPhase.MOVIES -> "Filme werden geladen"
    SyncPhase.SERIES -> "Serien werden geladen"
    SyncPhase.EPG -> "TV-Guide wird geladen"
    SyncPhase.CLEANUP -> "Aufräumen"
}

@Composable
private fun Clickable(title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(headlineContent = { Text(title) }, supportingContent = { Text(subtitle) }, modifier = Modifier.clickable(onClick = onClick))
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        modifier = Modifier.clickable { onChange(!checked) },
    )
}

@Composable
private fun SliderSetting(title: String, value: Float, range: ClosedFloatingPointRange<Float>, label: String, steps: Int = 0, onChange: (Float) -> Unit) {
    var local by remember(value) { mutableStateOf(value) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = local, onValueChange = { local = it }, onValueChangeFinished = { onChange(local) }, valueRange = range, steps = steps)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, label) -> FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) }) }
        }
    }
}

@Composable
private fun LanguageField(label: String, value: String?, onChange: (String?) -> Unit) {
    var text by remember(value) { mutableStateOf(value.orEmpty()) }
    OutlinedTextField(
        value = text,
        onValueChange = { v ->
            text = v.filter(Char::isLetter).take(3).lowercase()
            onChange(text.ifEmpty { null })
        },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun PinSettingsDialog(isPinSet: Boolean, onSave: (String, String?) -> Unit, onClear: (String) -> Unit, onDismiss: () -> Unit) {
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = newPin.length in 4..8 && newPin == confirm && (!isPinSet || current.length >= 4)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isPinSet) "PIN ändern" else "PIN festlegen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isPinSet) PinField("Aktueller PIN", current) { current = it }
                PinField("Neuer PIN (4–8 Ziffern)", newPin) { newPin = it }
                PinField("Neuen PIN wiederholen", confirm) { confirm = it }
                if (isPinSet) {
                    TextButton(onClick = { onClear(current) }, enabled = current.length >= 4) { Text("Kindersicherung deaktivieren") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(newPin, current.ifEmpty { null }) }, enabled = valid) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
private fun PinField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(8)) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    )
}

@Composable
private fun CredentialsDialog(title: String, hint: String, fields: List<Pair<String, Boolean>>, onSave: (List<String>) -> Unit, onDismiss: () -> Unit) {
    val values = remember { mutableStateOf(List(fields.size) { "" }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hint, style = MaterialTheme.typography.bodySmall)
                fields.forEachIndexed { index, (label, secret) ->
                    OutlinedTextField(
                        value = values.value[index],
                        onValueChange = { v -> values.value = values.value.toMutableList().also { it[index] = v } },
                        label = { Text(label) },
                        singleLine = true,
                        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                    )
                }
                Text("Leer speichern entfernt die hinterlegten Daten.", style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(values.value) }) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
private fun TraktDialog(
    connected: Boolean,
    configured: Boolean,
    login: TraktLoginState,
    onSaveClient: (String, String) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    var clientId by remember { mutableStateOf("") }
    var clientSecret by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Trakt.tv") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    login is TraktLoginState.AwaitingUser -> {
                        Text("Öffne ${login.verificationUrl} auf einem beliebigen Gerät und gib diesen Code ein:")
                        Text(login.userCode, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    connected -> Text("C0rePlayer ist mit deinem Trakt-Konto verbunden.")
                    else -> {
                        Text(
                            "Erstelle unter trakt.tv/oauth/applications eine eigene App (Redirect-URI: urn:ietf:wg:oauth:2.0:oob) und trage Client-ID und Secret ein.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(clientId, { clientId = it }, label = { Text("Client-ID") }, singleLine = true)
                        OutlinedTextField(clientSecret, { clientSecret = it }, label = { Text("Client-Secret") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                        TextButton(onClick = { onSaveClient(clientId, clientSecret) }, enabled = clientId.isNotBlank()) { Text("App-Daten speichern") }
                    }
                }
                if (login is TraktLoginState.Failed) Text(login.message, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            when {
                connected -> TextButton(onClick = onDisconnect) { Text("Trennen") }
                configured && login !is TraktLoginState.AwaitingUser -> TextButton(onClick = onConnect) { Text("Verbinden") }
                else -> Unit
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Schließen") } },
    )
}

