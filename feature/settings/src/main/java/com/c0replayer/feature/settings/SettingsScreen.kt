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
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.c0replayer.core.common.time.LocalizedTimeFormat
import java.time.format.FormatStyle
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
    val resources = LocalResources.current
    var editing by remember { mutableStateOf<SourceDraft?>(null) }
    var deleting by remember { mutableStateOf<SourceConfig?>(null) }
    var dialog by remember { mutableStateOf<DialogKind?>(null) }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it.resolve(resources))
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.settings_nav_label)) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val prefs = state.preferences
        val player = prefs.player
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp)) {
            header(R.string.settings_header_sources)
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
                    headlineContent = { Text(stringResource(R.string.settings_add_source)) },
                    supportingContent = { Text(stringResource(R.string.settings_add_source_types)) },
                    leadingContent = { Icon(Icons.Filled.Add, contentDescription = null) },
                    modifier = Modifier.clickable { editing = SourceDraft() },
                )
            }
            if (state.sources.size > 1) {
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.settings_sync_all)) },
                        leadingContent = { Icon(Icons.Filled.Sync, contentDescription = null) },
                        modifier = Modifier.clickable { viewModel.syncAll() },
                    )
                }
            }
            item { Clickable(stringResource(R.string.settings_manage_categories), stringResource(R.string.settings_manage_categories_summary), onOpenCategoryEditor) }

            header(R.string.settings_header_auto_sync)
            item {
                Choice(
                    title = stringResource(R.string.settings_background_sync),
                    options = listOf(
                        SyncInterval.OFF to stringResource(R.string.settings_sync_off),
                        SyncInterval.H6 to pluralStringResource(R.plurals.settings_sync_every_hours, 6, 6),
                        SyncInterval.H12 to pluralStringResource(R.plurals.settings_sync_every_hours, 12, 12),
                        SyncInterval.H24 to pluralStringResource(R.plurals.settings_sync_every_hours, 24, 24),
                    ),
                    selected = prefs.backgroundSync,
                    onSelect = { interval -> viewModel.setBackgroundSync(interval, prefs.syncWifiOnly) },
                )
            }
            if (prefs.backgroundSync != SyncInterval.OFF) {
                item {
                    Toggle(stringResource(R.string.settings_wifi_only), stringResource(R.string.settings_wifi_only_summary), prefs.syncWifiOnly) { v ->
                        viewModel.setBackgroundSync(prefs.backgroundSync, v)
                    }
                }
            }

            header(R.string.settings_header_playback)
            item {
                Choice(
                    title = stringResource(R.string.settings_decoder),
                    options = listOf(
                        DecoderMode.HARDWARE_PREFERRED to stringResource(R.string.settings_decoder_hw_preferred),
                        DecoderMode.HARDWARE_ONLY to stringResource(R.string.settings_decoder_hw_only),
                        DecoderMode.SOFTWARE_PREFERRED to stringResource(R.string.settings_decoder_sw_preferred),
                    ),
                    selected = player.decoderMode,
                    onSelect = { mode -> viewModel.updatePlayer { it.copy(decoderMode = mode) } },
                )
            }
            item {
                Toggle(stringResource(R.string.settings_smart_reconnect), stringResource(R.string.settings_smart_reconnect_summary), player.smartReconnect) { v ->
                    viewModel.updatePlayer { it.copy(smartReconnect = v) }
                }
            }
            item {
                SliderSetting(stringResource(R.string.settings_max_reconnects), player.maxReconnectAttempts.toFloat(), 1f..20f, "${player.maxReconnectAttempts}") { v ->
                    viewModel.updatePlayer { it.copy(maxReconnectAttempts = v.roundToInt()) }
                }
            }
            item {
                SliderSetting(stringResource(R.string.settings_buffer), player.minBufferMs / 1000f, 5f..60f, stringResource(R.string.settings_value_seconds, player.minBufferMs / 1000)) { v ->
                    viewModel.updatePlayer { it.copy(minBufferMs = v.roundToInt() * 1000, maxBufferMs = maxOf(it.maxBufferMs, v.roundToInt() * 1000 + 10_000)) }
                }
            }
            item {
                SliderSetting(stringResource(R.string.settings_seek_step), player.seekIncrementMs / 1000f, 5f..60f, stringResource(R.string.settings_value_seconds, player.seekIncrementMs / 1000)) { v ->
                    viewModel.updatePlayer { it.copy(seekIncrementMs = v.roundToInt() * 1000) }
                }
            }
            item {
                Toggle(stringResource(R.string.settings_tunneling), stringResource(R.string.settings_tunneling_summary), player.tunneling) { v ->
                    viewModel.updatePlayer { it.copy(tunneling = v) }
                }
            }
            item {
                Toggle(stringResource(R.string.settings_auto_pip), stringResource(R.string.settings_auto_pip_summary), player.autoEnterPip) { v ->
                    viewModel.updatePlayer { it.copy(autoEnterPip = v) }
                }
            }
            item {
                LanguageField(stringResource(R.string.settings_preferred_audio), player.preferredAudioLanguage) { v ->
                    viewModel.updatePlayer { it.copy(preferredAudioLanguage = v) }
                }
            }
            item {
                LanguageField(stringResource(R.string.settings_preferred_subtitles), player.preferredSubtitleLanguage) { v ->
                    viewModel.updatePlayer { it.copy(preferredSubtitleLanguage = v) }
                }
            }

            header(R.string.settings_header_tv_guide)
            item {
                SliderSetting(stringResource(R.string.settings_epg_offset), player.epgGlobalOffsetMinutes.toFloat(), -180f..180f, stringResource(R.string.settings_value_minutes, player.epgGlobalOffsetMinutes), steps = 23) { v ->
                    viewModel.updatePlayer { it.copy(epgGlobalOffsetMinutes = (v / 15f).roundToInt() * 15) }
                }
            }
            item {
                SliderSetting(stringResource(R.string.settings_epg_keep), prefs.epgDaysToKeep.toFloat(), 1f..14f, pluralStringResource(R.plurals.settings_value_days, prefs.epgDaysToKeep, prefs.epgDaysToKeep)) { v ->
                    viewModel.updatePreferences { it.copy(epgDaysToKeep = v.roundToInt()) }
                }
            }
            item {
                Toggle(stringResource(R.string.settings_reminders), stringResource(R.string.settings_reminders_summary), prefs.remindersEnabled) { v ->
                    viewModel.updatePreferences { it.copy(remindersEnabled = v) }
                }
            }
            item {
                SliderSetting(stringResource(R.string.settings_reminder_lead), prefs.reminderLeadMinutes.toFloat(), 0f..30f, stringResource(R.string.settings_value_minutes, prefs.reminderLeadMinutes)) { v ->
                    viewModel.updatePreferences { it.copy(reminderLeadMinutes = v.roundToInt()) }
                }
            }

            header(R.string.settings_header_parental)
            item {
                Clickable(
                    stringResource(if (state.isPinSet) R.string.settings_pin_change_or_remove else R.string.settings_pin_set),
                    stringResource(if (state.isPinSet) R.string.settings_pin_active else R.string.settings_pin_summary),
                ) { dialog = DialogKind.PIN }
            }

            header(R.string.settings_header_services)
            item {
                Clickable(
                    stringResource(R.string.settings_opensubtitles),
                    stringResource(if (state.openSubtitlesConfigured) R.string.settings_opensubtitles_configured else R.string.settings_opensubtitles_missing),
                ) { dialog = DialogKind.OPEN_SUBTITLES }
            }
            item {
                Clickable(
                    stringResource(R.string.settings_trakt),
                    stringResource(
                        when {
                            state.traktConnected -> R.string.settings_trakt_connected
                            state.traktConfigured -> R.string.settings_trakt_configured
                            else -> R.string.settings_trakt_missing
                        },
                    ),
                ) { dialog = DialogKind.TRAKT }
            }

            header(R.string.settings_header_appearance)
            item {
                Choice(
                    title = stringResource(R.string.settings_theme),
                    options = listOf(
                        ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                        ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                        ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                    ),
                    selected = prefs.themeMode,
                    onSelect = { mode -> viewModel.updatePreferences { it.copy(themeMode = mode) } },
                )
            }
            item {
                Toggle(stringResource(R.string.settings_dynamic_color), stringResource(R.string.settings_dynamic_color_summary), prefs.dynamicColor) { v ->
                    viewModel.updatePreferences { it.copy(dynamicColor = v) }
                }
            }

            header(R.string.settings_header_storage)
            item { Clickable(stringResource(R.string.settings_offline_downloads), stringResource(R.string.settings_offline_downloads_summary), onOpenDownloads) }
            item { Clickable(stringResource(R.string.settings_clear_image_cache), stringResource(R.string.settings_clear_image_cache_summary), viewModel::clearImageCache) }
            item { Clickable(stringResource(R.string.settings_clear_epg), stringResource(R.string.settings_clear_epg_summary), viewModel::clearEpg) }

            header(R.string.settings_header_about)
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_about_version, appVersion)) },
                    supportingContent = {
                        Text(stringResource(R.string.settings_about_text))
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
            title = { Text(stringResource(R.string.settings_delete_source_title)) },
            text = { Text(stringResource(R.string.settings_delete_source_message, source.name)) },
            confirmButton = { TextButton(onClick = { viewModel.deleteSource(source); deleting = null }) { Text(stringResource(R.string.settings_remove)) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.settings_cancel)) } },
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
            title = stringResource(R.string.settings_opensubtitles),
            hint = stringResource(R.string.settings_opensubtitles_hint),
            fields = listOf(
                stringResource(R.string.settings_opensubtitles_api_key) to true,
                stringResource(R.string.settings_opensubtitles_username) to false,
                stringResource(R.string.settings_opensubtitles_password) to true,
            ),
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

private fun LazyListScope.header(@StringRes titleRes: Int) {
    item(key = "header-$titleRes") {
        Column {
            HorizontalDivider()
            Text(stringResource(titleRes), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp))
        }
    }
}

@Composable
private fun SourceRow(source: SourceConfig, status: SyncStatus, onEdit: () -> Unit, onSync: () -> Unit, onDelete: () -> Unit) {
    val running = status as? SyncStatus.Running
    val isRunning = running?.sourceId == source.id
    val locale = LocalConfiguration.current.locales[0]
    val syncedFormat = remember(locale) { LocalizedTimeFormat.dateTime(locale, FormatStyle.SHORT, FormatStyle.SHORT) }
    val numberFormat = remember(locale) { java.text.NumberFormat.getIntegerInstance(locale) }
    val lastSyncedAt = source.lastSyncedAt
    val subtitle = when {
        isRunning -> stringResource(phaseLabel(running!!.phase)) +
            if (running.processed > 0) " · ${numberFormat.format(running.processed)}" else ""
        status is SyncStatus.Failed && status.sourceId == source.id -> stringResource(R.string.settings_sync_error, status.message)
        status is SyncStatus.Finished && status.sourceId == source.id -> with(status.report) {
            listOfNotNull(
                channels.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_channels, it, it) },
                movies.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_movies, it, it) },
                series.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_series, it, it) },
                programs.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.settings_count_programs, it, it) },
            ).joinToString(" · ").ifEmpty { stringResource(R.string.settings_sync_nothing_found) } +
                warnings.firstOrNull()?.let { "\n$it" }.orEmpty()
        }
        lastSyncedAt != null -> stringResource(R.string.settings_last_synced, LocalizedTimeFormat.format(syncedFormat, lastSyncedAt))
        else -> stringResource(R.string.settings_never_synced)
    }
    Column {
        ListItem(
            headlineContent = { Text(source.name) },
            overlineContent = { Text(source.type.label()) },
            supportingContent = { Text(subtitle) },
            trailingContent = {
                Row {
                    IconButton(onClick = onSync, enabled = !isRunning) { Icon(Icons.Filled.Sync, contentDescription = stringResource(R.string.settings_sync)) }
                    IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.settings_remove)) }
                }
            },
            modifier = Modifier.clickable(onClick = onEdit),
        )
        if (isRunning) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
    }
}

@StringRes
private fun phaseLabel(phase: SyncPhase): Int = when (phase) {
    SyncPhase.CONNECTING -> R.string.settings_phase_connecting
    SyncPhase.CHANNELS -> R.string.settings_phase_channels
    SyncPhase.MOVIES -> R.string.settings_phase_movies
    SyncPhase.SERIES -> R.string.settings_phase_series
    SyncPhase.EPG -> R.string.settings_phase_epg
    SyncPhase.CLEANUP -> R.string.settings_phase_cleanup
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
        title = { Text(stringResource(if (isPinSet) R.string.settings_pin_change else R.string.settings_pin_set)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isPinSet) PinField(stringResource(R.string.settings_pin_current), current) { current = it }
                PinField(stringResource(R.string.settings_pin_new), newPin) { newPin = it }
                PinField(stringResource(R.string.settings_pin_repeat), confirm) { confirm = it }
                if (isPinSet) {
                    TextButton(onClick = { onClear(current) }, enabled = current.length >= 4) { Text(stringResource(R.string.settings_pin_disable)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(newPin, current.ifEmpty { null }) }, enabled = valid) { Text(stringResource(R.string.settings_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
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
                Text(stringResource(R.string.settings_credentials_clear_hint), style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(values.value) }) { Text(stringResource(R.string.settings_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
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
        title = { Text(stringResource(R.string.settings_trakt)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    login is TraktLoginState.AwaitingUser -> {
                        Text(stringResource(R.string.settings_trakt_open_url, login.verificationUrl))
                        Text(login.userCode, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    connected -> Text(stringResource(R.string.settings_trakt_connected_message))
                    else -> {
                        Text(
                            stringResource(R.string.settings_trakt_setup_hint),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(clientId, { clientId = it }, label = { Text(stringResource(R.string.settings_trakt_client_id)) }, singleLine = true)
                        OutlinedTextField(clientSecret, { clientSecret = it }, label = { Text(stringResource(R.string.settings_trakt_client_secret)) }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                        TextButton(onClick = { onSaveClient(clientId, clientSecret) }, enabled = clientId.isNotBlank()) { Text(stringResource(R.string.settings_trakt_save_client)) }
                    }
                }
                if (login is TraktLoginState.Failed) Text(login.message, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            when {
                connected -> TextButton(onClick = onDisconnect) { Text(stringResource(R.string.settings_trakt_disconnect)) }
                configured && login !is TraktLoginState.AwaitingUser -> TextButton(onClick = onConnect) { Text(stringResource(R.string.settings_trakt_connect)) }
                else -> Unit
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_close)) } },
    )
}

