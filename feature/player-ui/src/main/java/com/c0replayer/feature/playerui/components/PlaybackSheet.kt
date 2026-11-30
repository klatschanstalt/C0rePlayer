package com.c0replayer.feature.playerui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.player.engine.PlayerUiState
import com.c0replayer.core.player.engine.VideoQualityOption
import com.c0replayer.feature.playerui.R
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay

/** Auswahl der Wiedergabegeschwindigkeit (nur VOD). */
internal val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/** Auswahl des Sleep-Timers in Minuten. */
internal val SLEEP_TIMER_MINUTES = listOf(15, 30, 45, 60, 90)

/** Aktionen des Wiedergabe-Menüs. `onToggleStats == null` blendet den Experten-Abschnitt aus. */
data class PlaybackSheetActions(
    val onSelectQuality: (VideoQualityOption?) -> Unit,
    val onSelectSpeed: (Float) -> Unit,
    val onStartSleepTimer: (Int) -> Unit,
    val onSleepAtEndOfItem: () -> Unit,
    val onCancelSleepTimer: () -> Unit,
    val onResetZoom: () -> Unit,
    val onToggleStats: (() -> Unit)? = null,
)

internal fun formatSpeed(speed: Float, locale: Locale): String =
    NumberFormat.getInstance(locale).apply { maximumFractionDigits = 2 }.format(speed)

/** Wiedergabe-Menü als Bottom-Sheet; Inhalt in [PlaybackSheetContent]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackSheet(
    playback: PlayerUiState,
    zoomed: Boolean,
    statsVisible: Boolean,
    actions: PlaybackSheetActions,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(playback.sleepTimerEndsAtMs) {
        while (playback.sleepTimerEndsAtMs != null) {
            nowMs = System.currentTimeMillis()
            delay(1_000)
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        PlaybackSheetContent(
            playback = playback,
            zoomed = zoomed,
            statsVisible = statsVisible,
            nowMs = nowMs,
            actions = actions,
        )
    }
}

/** Inhalt des Wiedergabe-Menüs (ohne Sheet-Hülle, damit er auch in Screenshot-Tests gerendert werden kann). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackSheetContent(
    playback: PlayerUiState,
    zoomed: Boolean,
    statsVisible: Boolean,
    nowMs: Long,
    actions: PlaybackSheetActions,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val isVod = !playback.isLive
    val chipShape = MaterialTheme.shapes.small
    Column(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.playerui_playback_menu), style = MaterialTheme.typography.titleMedium)

        if (playback.videoQualities.size >= 2) {
            SectionTitle(stringResource(R.string.playerui_quality))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = playback.qualityAuto,
                    onClick = { actions.onSelectQuality(null) },
                    label = { Text(stringResource(R.string.playerui_quality_auto)) },
                    modifier = Modifier.c0reFocusIndication(shape = chipShape, focusedScale = 1f),
                )
                playback.videoQualities.forEach { option ->
                    FilterChip(
                        selected = !playback.qualityAuto && option.isSelected,
                        onClick = { actions.onSelectQuality(option) },
                        label = { Text(option.label) },
                        modifier = Modifier.c0reFocusIndication(shape = chipShape, focusedScale = 1f),
                    )
                }
            }
        }

        if (isVod) {
            SectionTitle(stringResource(R.string.playerui_speed))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PLAYBACK_SPEEDS.forEach { speed ->
                    FilterChip(
                        selected = abs(playback.playbackSpeed - speed) < 0.01f,
                        onClick = { actions.onSelectSpeed(speed) },
                        label = { Text(stringResource(R.string.playerui_speed_value, formatSpeed(speed, locale))) },
                        modifier = Modifier.c0reFocusIndication(shape = chipShape, focusedScale = 1f),
                    )
                }
            }
        }

        SectionTitle(stringResource(R.string.playerui_sleep_timer))
        val sleepEnd = playback.sleepTimerEndsAtMs
        val sleepActive = sleepEnd != null || playback.sleepAtEndOfItem
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(
                selected = !sleepActive,
                onClick = actions.onCancelSleepTimer,
                label = { Text(stringResource(R.string.playerui_sleep_off)) },
                modifier = Modifier.c0reFocusIndication(shape = chipShape, focusedScale = 1f),
            )
            SLEEP_TIMER_MINUTES.forEach { minutes ->
                FilterChip(
                    selected = false,
                    onClick = { actions.onStartSleepTimer(minutes) },
                    label = { Text(stringResource(R.string.playerui_sleep_minutes, minutes)) },
                    modifier = Modifier.c0reFocusIndication(shape = chipShape, focusedScale = 1f),
                )
            }
            if (isVod) {
                FilterChip(
                    selected = playback.sleepAtEndOfItem,
                    onClick = actions.onSleepAtEndOfItem,
                    label = { Text(stringResource(R.string.playerui_sleep_end_of_item)) },
                    modifier = Modifier.c0reFocusIndication(shape = chipShape, focusedScale = 1f),
                )
            }
        }
        when {
            sleepEnd != null -> Text(
                stringResource(R.string.playerui_sleep_remaining, TimeFormat.formatDuration((sleepEnd - nowMs).coerceAtLeast(0))),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            playback.sleepAtEndOfItem -> Text(
                stringResource(R.string.playerui_sleep_at_end_active),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (zoomed) {
            FilledTonalButton(
                onClick = actions.onResetZoom,
                modifier = Modifier.c0reFocusIndication(shape = MaterialTheme.shapes.large),
            ) { Text(stringResource(R.string.playerui_zoom_reset)) }
        }

        actions.onToggleStats?.let { toggle ->
            SectionTitle(stringResource(R.string.playerui_expert_section))
            Row(
                Modifier
                    .fillMaxWidth()
                    .c0reFocusIndication(shape = MaterialTheme.shapes.small, focusedScale = 1f)
                    .toggleable(value = statsVisible, role = Role.Switch, onValueChange = { toggle() })
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.playerui_stats_toggle), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(checked = statsVisible, onCheckedChange = null)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}
