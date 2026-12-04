package com.c0replayer.desktop.ui.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import com.c0replayer.core.common.AppResult
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassChip
import com.c0replayer.core.designsystem.component.GlassTextField
import com.c0replayer.core.designsystem.icons.C0reIcons
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.network.opensubtitles.SubtitleResult
import com.c0replayer.desktop.formatTime
import com.c0replayer.desktop.mpv.MpvPlayer
import com.c0replayer.desktop.ui.Texts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Einfacher Hover-Tooltip (nach 500 ms) über dem Inhalt; funktioniert ohne experimentelle Foundation-API. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun HintTooltip(text: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var hovered by remember { mutableStateOf(false) }
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(hovered) {
        show = false
        if (hovered) {
            delay(TOOLTIP_DELAY_MS)
            show = true
        }
    }
    Box(
        modifier
            .onPointerEvent(PointerEventType.Enter) { hovered = true }
            .onPointerEvent(PointerEventType.Exit) { hovered = false }
            .onPointerEvent(PointerEventType.Press) { hovered = false },
    ) {
        content()
        if (show) {
            Popup(alignment = Alignment.TopCenter, offset = IntOffset(0, -TOOLTIP_OFFSET_PX)) {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 4.dp) {
                    Text(text, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private const val TOOLTIP_DELAY_MS = 500L
private const val TOOLTIP_OFFSET_PX = 40

/** Optionen-Panel im Player: Audio-Versatz, Tempo, Bildmodus, Sleep-Timer, Qualität, Statistik, extern, OpenSubtitles. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun PlayerOptionsMenu(
    player: MpvPlayer,
    ui: PlayerUi,
    isLive: Boolean,
    title: String,
    nowMs: Long,
    texts: Texts,
    onDismiss: () -> Unit,
) {
    val session = ui.session
    var variants by remember { mutableStateOf<List<VideoVariant>>(emptyList()) }
    var qualityRefresh by remember { mutableIntStateOf(0) }
    var showSubs by remember { mutableStateOf(false) }
    LaunchedEffect(qualityRefresh) {
        withContext(Dispatchers.IO) {
            variants = VideoVariants.parse(player.getProperty("track-list"))
        }
    }
    val delayMs = session.audioDelayOverrideMs ?: session.audioDelayBaseMs

    Column(
        Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(vertical = C0reTheme.spacing.s),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
    ) {
        Section(texts.pmAudioDelay) {
            HintTooltip(texts.pmAudioDelayTip) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
                    GlassButton(onClick = { session.setAudioDelay(player, AudioDelayLogic.step(delayMs, -AudioDelayLogic.STEP_MS)) }, style = GlassButtonStyle.Ghost) { Text("−${AudioDelayLogic.STEP_MS} ms") }
                    Text(AudioDelayLogic.label(delayMs), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = C0reTheme.spacing.s))
                    GlassButton(onClick = { session.setAudioDelay(player, AudioDelayLogic.step(delayMs, AudioDelayLogic.STEP_MS)) }, style = GlassButtonStyle.Ghost) { Text("+${AudioDelayLogic.STEP_MS} ms") }
                    GlassButton(onClick = { session.setAudioDelay(player, 0) }, style = GlassButtonStyle.Ghost) { Text(texts.pmReset) }
                }
            }
        }
        Section(texts.pmSpeed) {
            if (isLive) {
                Text(texts.pmSpeedLiveOff, style = MaterialTheme.typography.bodySmall)
            } else {
                HintTooltip(texts.pmSpeedTip) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
                        SpeedLogic.STEPS.forEach { s ->
                            GlassChip(selected = kotlin.math.abs(session.speed - s) < 0.001, onClick = { session.setSpeed(player, s) }, label = SpeedLogic.label(s))
                        }
                    }
                }
            }
        }
        Section(texts.pmZoom) {
            HintTooltip(texts.pmZoomTip) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
                    ZoomMode.entries.forEach { mode ->
                        GlassChip(selected = session.zoom == mode, onClick = { session.setZoom(player, mode) }, label = zoomLabel(mode, texts))
                    }
                }
            }
        }
        Section(texts.pmSleep) {
            val sleep = session.sleep
            HintTooltip(texts.pmSleepTip) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
                    GlassChip(selected = !sleep.active, onClick = { session.sleep = sleep.cancel() }, label = texts.pmSleepOff)
                    SleepTimerState.MINUTES.forEach { m ->
                        GlassChip(selected = sleep.step == SleepTimerState.MINUTES.indexOf(m) && sleep.endsAtMs != null, onClick = { session.sleep = sleep.startMinutes(m, System.currentTimeMillis()) }, label = texts.pmSleepMinutes(m))
                    }
                    if (!isLive) GlassChip(selected = sleep.atEndOfItem, onClick = { session.sleep = sleep.endOfItem() }, label = texts.pmSleepEndOfItem)
                }
            }
            sleep.remainingMs(nowMs)?.let { Text(texts.pmSleepRemaining(formatTime(it / 1000.0)), style = MaterialTheme.typography.bodySmall) }
            if (sleep.atEndOfItem) Text(texts.pmSleepAtEndActive, style = MaterialTheme.typography.bodySmall)
        }
        Section(texts.pmQuality) {
            if (variants.size < 2) {
                Text(texts.pmQualityNone, style = MaterialTheme.typography.bodySmall)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
                    GlassChip(selected = session.qualityAuto, onClick = {
                        session.qualityAuto = true
                        player.setProperty("vid", "auto")
                        qualityRefresh++
                    }, label = texts.pmQualityAuto)
                    variants.forEach { v ->
                        GlassChip(selected = !session.qualityAuto && v.selected, onClick = {
                            session.qualityAuto = false
                            player.setProperty("vid", v.id.toString())
                            qualityRefresh++
                        }, label = v.label)
                    }
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs), verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
            HintTooltip(texts.pmStatsTip) {
                GlassButton(onClick = ui.onToggleStats, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Info) { Text(texts.pmStats) }
            }
            ui.onOpenExternal?.let { open ->
                HintTooltip(texts.pmExternalTip) {
                    GlassButton(onClick = open, style = GlassButtonStyle.Ghost) { Text(texts.pmExternal) }
                }
            }
            ui.extras.subtitles?.let {
                HintTooltip(texts.pmOpenSubsTip) {
                    GlassButton(onClick = { showSubs = !showSubs }, style = GlassButtonStyle.Ghost, leadingIcon = C0reIcons.Subtitles) { Text(texts.pmOpenSubs) }
                }
            }
            GlassButton(onClick = onDismiss, style = GlassButtonStyle.Ghost) { Text(texts.pmClose) }
        }
        val provider = ui.extras.subtitles
        if (showSubs && provider != null) SubtitleSearchPanel(player, provider, title, texts)
        Text(texts.pmShortcutsExtra, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        content()
    }
}

private fun zoomLabel(mode: ZoomMode, texts: Texts): String = when (mode) {
    ZoomMode.FIT -> texts.pmZoomFit
    ZoomMode.FILL -> texts.pmZoomFill
    ZoomMode.ZOOM -> texts.pmZoomCrop
    ZoomMode.RATIO_16_9 -> "16:9"
    ZoomMode.RATIO_4_3 -> "4:3"
}

/** OpenSubtitles-Suche (Titel), Ergebnisliste, Download und `sub-add`. Ohne API-Key: Hinweis auf die Einstellungen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubtitleSearchPanel(player: MpvPlayer, provider: SubtitleSearchProvider, title: String, texts: Texts) {
    val scope = rememberCoroutineScope()
    var hasKey by remember { mutableStateOf<Boolean?>(null) }
    var query by remember { mutableStateOf(title) }
    var results by remember { mutableStateOf<List<SubtitleResult>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { hasKey = provider.hasApiKey() }
    Column(verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs)) {
        when (hasKey) {
            null -> Unit
            false -> Text(texts.pmSubsNoKey, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            true -> {
                Row(horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    GlassTextField(query, { query = it }, Modifier.weight(1f), label = texts.pmSubsQuery, onImeAction = null)
                    GlassButton(onClick = {
                        if (busy || query.isBlank()) return@GlassButton
                        scope.launch {
                            busy = true
                            status = texts.pmSubsSearching
                            when (val r = provider.search(query.trim(), java.util.Locale.getDefault().language)) {
                                is AppResult.Success -> {
                                    results = r.data.sortedByDescending { it.downloadCount }.take(MAX_RESULTS)
                                    status = if (results.isEmpty()) texts.pmSubsNone else null
                                }
                                is AppResult.Error -> status = texts.pmSubsFailed
                            }
                            busy = false
                        }
                    }, style = GlassButtonStyle.Ghost, enabled = !busy) { Text(texts.pmSubsSearch) }
                }
                status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                results.forEach { r ->
                    GlassButton(onClick = {
                        if (busy) return@GlassButton
                        scope.launch {
                            busy = true
                            status = texts.pmSubsLoading
                            status = when (val f = provider.fetch(r)) {
                                is AppResult.Success -> {
                                    player.addSubtitleFile(f.data.path)
                                    texts.pmSubsLoaded
                                }
                                is AppResult.Error -> texts.pmSubsFailed
                            }
                            busy = false
                        }
                    }, style = GlassButtonStyle.Ghost, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "${r.language.uppercase(Locale.ROOT)} · ${r.release} · ↓${r.downloadCount}" + if (r.hearingImpaired) " · HI" else "",
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private const val MAX_RESULTS = 20
