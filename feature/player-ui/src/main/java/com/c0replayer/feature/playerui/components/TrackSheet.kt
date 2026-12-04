package com.c0replayer.feature.playerui.components

import com.c0replayer.core.player.text.SubtitleOffset
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.c0replayer.feature.playerui.R
import com.c0replayer.core.designsystem.component.GlassBottomSheet
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassSegmentedTabs
import com.c0replayer.core.designsystem.component.GlassSlider
import com.c0replayer.core.designsystem.component.GlassSwitch
import com.c0replayer.core.designsystem.theme.C0reBrand
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.c0replayer.core.model.SubtitleStyle
import com.c0replayer.core.network.opensubtitles.SubtitleResult
import com.c0replayer.core.player.engine.PlayerUiState
import com.c0replayer.core.player.engine.TrackOption
import com.c0replayer.feature.playerui.SubtitleSearchState
import kotlin.math.roundToInt

private val TEXT_COLOR_PRESETS = listOf(
    R.string.playerui_color_white to 0xFFFFFFFFL,
    R.string.playerui_color_yellow to 0xFFFFEB3BL,
    R.string.playerui_color_cyan to 0xFF4DD0E1L,
    R.string.playerui_color_green to 0xFF81C784L,
)

/** Tonspur-/Untertitel-Menü inkl. OpenSubtitles-Suche und Untertitel-Styler. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackSheet(
    playback: PlayerUiState,
    hasApiKey: Boolean,
    initialQuery: String,
    initialLanguage: String,
    search: SubtitleSearchState,
    subtitleStyle: SubtitleStyle,
    onSelectTrack: (TrackOption) -> Unit,
    onDisableSubtitles: () -> Unit,
    onSearch: (query: String, language: String) -> Unit,
    onDownload: (SubtitleResult) -> Unit,
    onPickLocalSubtitle: () -> Unit,
    onSubtitleDelay: (Long) -> Unit,
    onStylePreview: (SubtitleStyle) -> Unit,
    onSaveStyle: (SubtitleStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var language by rememberSaveable { mutableStateOf(initialLanguage) }
    var style by remember { mutableStateOf(subtitleStyle) }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    fun updateStyle(newStyle: SubtitleStyle) {
        style = newStyle
        onStylePreview(newStyle)
    }

    GlassBottomSheet(onDismiss = onDismiss, sheetState = sheetState) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                GlassSegmentedTabs(
                    tabs = listOf(
                        stringResource(R.string.playerui_audio_track),
                        stringResource(R.string.playerui_subtitles),
                        stringResource(R.string.playerui_subtitle_style),
                    ),
                    selected = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (tab == 0) {
            if (playback.audioTracks.isEmpty()) {
                item { Hint(stringResource(R.string.playerui_no_audio_tracks)) }
            } else {
                items(playback.audioTracks, key = { "a${it.groupIndex}_${it.trackIndex}" }, contentType = { "TrackSheet-audioTracks" }) { track ->
                    SelectableRow(track.label, selected = track.isSelected, enabled = track.isSupported) { onSelectTrack(track) }
                }
            }

            }
            if (tab == 1) {
            item { SelectableRow(stringResource(R.string.playerui_subtitles_off), selected = !playback.subtitlesEnabled, onClick = onDisableSubtitles) }
            items(playback.textTracks, key = { "t${it.groupIndex}_${it.trackIndex}" }, contentType = { "TrackSheet-textTracks" }) { track ->
                SelectableRow(
                    track.label,
                    selected = playback.subtitlesEnabled && track.isSelected,
                    enabled = track.isSupported,
                ) { onSelectTrack(track) }
            }

            item {
                SelectableRow(stringResource(R.string.playerui_subtitle_local_file), selected = false, onClick = onPickLocalSubtitle)
            }
            item { SubtitleDelayRow(playback.subtitleDelayMs, onSubtitleDelay) }
            item { SectionHeader(stringResource(R.string.playerui_opensubtitles_search)) }
            if (!hasApiKey) {
                item { Hint(stringResource(R.string.playerui_opensubtitles_missing_key)) }
            } else {
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text(stringResource(R.string.playerui_subtitle_query)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearch(query, language) }),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = language,
                            onValueChange = { language = it.take(12) },
                            label = { Text(stringResource(R.string.playerui_subtitle_language)) },
                            singleLine = true,
                            modifier = Modifier.width(96.dp),
                        )
                        IconButton(onClick = { onSearch(query, language) }, enabled = !search.isSearching) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.playerui_search))
                        }
                    }
                }
                if (search.isSearching) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
                search.message?.let { message -> item { Hint(message.resolve(LocalResources.current)) } }
                items(search.results, key = { "os${it.fileId}" }, contentType = { "TrackSheet-results" }) { result ->
                    SubtitleResultRow(result, downloading = search.downloadingFileId == result.fileId) { onDownload(result) }
                }
            }

            }
            if (tab == 2) {
                item { SubtitleStyler(style = style, onChange = ::updateStyle, onSave = { onSaveStyle(style) }) }
            }
            item { Spacer(Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun SelectableRow(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp)) {
            if (selected) Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.playerui_selected), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            if (enabled) label else stringResource(R.string.playerui_track_unsupported, label),
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SubtitleResultRow(result: SubtitleResult, downloading: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = !downloading, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(result.release.ifBlank { result.fileName.orEmpty() }, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val downloads = pluralStringResource(R.plurals.playerui_subtitle_downloads, result.downloadCount, result.downloadCount)
            val hearingImpaired = stringResource(R.string.playerui_subtitle_hearing_impaired)
            val trusted = stringResource(R.string.playerui_subtitle_trusted)
            val details = buildList {
                add(result.language.uppercase())
                add(downloads)
                if (result.hearingImpaired) add(hearingImpaired)
                if (result.fromTrusted) add(trusted)
            }.joinToString(" · ")
            Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (downloading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.playerui_subtitle_load))
        }
    }
}

@Composable
private fun SubtitleStyler(style: SubtitleStyle, onChange: (SubtitleStyle) -> Unit, onSave: () -> Unit) {
    val backgroundAlpha = ((style.backgroundColor ushr 24) and 0xFF).toFloat() / 255f
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.playerui_text_size, (style.textSizeScale * 100).roundToInt()), style = MaterialTheme.typography.bodyMedium)
        GlassSlider(
            value = style.textSizeScale,
            onValueChange = { onChange(style.copy(textSizeScale = (it * 20).roundToInt() / 20f)) },
            valueRange = 0.5f..2.0f,
        )
        Text(
            stringResource(R.string.playerui_subtitle_position, (style.bottomPaddingFraction * 100).roundToInt()),
            style = MaterialTheme.typography.bodyMedium,
        )
        GlassSlider(
            value = style.bottomPaddingFraction.coerceIn(0f, 0.5f),
            onValueChange = { onChange(style.copy(bottomPaddingFraction = (it * 50).roundToInt() / 50f)) },
            valueRange = 0f..0.5f,
        )
        Text(stringResource(R.string.playerui_background_opacity, (backgroundAlpha * 100).roundToInt()), style = MaterialTheme.typography.bodyMedium)
        GlassSlider(
            value = backgroundAlpha,
            onValueChange = { alpha ->
                val a = (alpha * 255).roundToInt().coerceIn(0, 255).toLong()
                onChange(style.copy(backgroundColor = (a shl 24) or (style.backgroundColor and 0x00FFFFFFL)))
            },
            valueRange = 0f..1f,
        )
        Text(stringResource(R.string.playerui_text_color), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            TEXT_COLOR_PRESETS.forEach { (nameRes, color) ->
                val selected = style.textColor == color
                Box(
                    Modifier
                        .size(36.dp)
                        .background(Color(color.toInt()), CircleShape)
                        .border(
                            BorderStroke(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                            CircleShape,
                        )
                        .clickable { onChange(style.copy(textColor = color)) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) Icon(Icons.Filled.Check, contentDescription = stringResource(nameRes), tint = C0reBrand.Abyss, modifier = Modifier.size(18.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.playerui_outline), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            GlassSwitch(checked = style.edgeOutline, onCheckedChange = { onChange(style.copy(edgeOutline = it)) })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            GlassButton(onClick = { onChange(SubtitleStyle()) }, style = GlassButtonStyle.Ghost) { Text(stringResource(R.string.playerui_default)) }
            GlassButton(onClick = onSave) { Text(stringResource(R.string.playerui_save)) }
        }
    }
}

/** Untertitel-Versatz (Sitzung): −/+ 100 ms und Zurücksetzen; positiv = Untertitel später. */
@Composable
private fun SubtitleDelayRow(delayMs: Long, onChange: (Long) -> Unit) {
    val step = SubtitleOffset.STEP_MS
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.playerui_subtitle_delay, delayMs.toInt()),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        GlassButton(onClick = { onChange(delayMs - step) }, style = GlassButtonStyle.Ghost, enabled = delayMs > SubtitleOffset.MIN_DELAY_MS) {
            Text(stringResource(R.string.playerui_subtitle_delay_minus))
        }
        GlassButton(onClick = { onChange(delayMs + step) }, style = GlassButtonStyle.Ghost, enabled = delayMs < SubtitleOffset.MAX_DELAY_MS) {
            Text(stringResource(R.string.playerui_subtitle_delay_plus))
        }
        GlassButton(onClick = { onChange(0) }, style = GlassButtonStyle.Ghost, enabled = delayMs != 0L) {
            Text(stringResource(R.string.playerui_default))
        }
    }
}
