package com.c0replayer.feature.playerui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.c0replayer.feature.playerui.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.c0replayer.core.designsystem.component.GlassBottomSheet
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import com.c0replayer.core.designsystem.component.GlassSlider
import com.c0replayer.core.designsystem.component.GlassSwitch
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.theme.tabularNumbers
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.model.PlayerSettings
import kotlin.math.roundToInt

private const val STEP_MS = 50
private const val MIN_MS = PlayerSettings.AUDIO_DELAY_MIN_MS
private const val MAX_MS = PlayerSettings.AUDIO_DELAY_MAX_MS

/** Rundet auf das 50-ms-Raster und klemmt auf -2000 … +2000 ms. */
internal fun snapAudioDelay(value: Float): Int =
    ((value / STEP_MS).roundToInt() * STEP_MS).coerceIn(MIN_MS, MAX_MS)

/** Audio-Delay-HUD: Slider in 50-ms-Schritten, Feinjustierung ±50 ms und Zurücksetzen – wirkt sofort. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioDelaySheet(
    delayMs: Int,
    onDelayChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    nightMode: Boolean = false,
    onNightModeChange: ((Boolean) -> Unit)? = null,
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    var value by remember { mutableIntStateOf(delayMs) }

    fun apply(newValue: Int) {
        val snapped = snapAudioDelay(newValue.toFloat())
        if (snapped != value) {
            value = snapped
            onDelayChange(snapped)
        }
    }

    GlassBottomSheet(onDismiss = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.playerui_audio_delay), style = MaterialTheme.typography.titleMedium)
            Text(
                TimeFormat.formatSignedMillis(value.toLong()),
                style = MaterialTheme.typography.headlineMedium.tabularNumbers(),
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                when {
                    value > 0 -> stringResource(R.string.playerui_audio_delay_later)
                    value < 0 -> stringResource(R.string.playerui_audio_delay_earlier)
                    else -> stringResource(R.string.playerui_audio_delay_none)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GlassSlider(
                value = value.toFloat(),
                onValueChange = { apply(snapAudioDelay(it)) },
                valueRange = MIN_MS.toFloat()..MAX_MS.toFloat(),
                steps = (MAX_MS - MIN_MS) / STEP_MS - 1,
                modifier = Modifier
                    .fillMaxWidth()
                    // D-Pad/Tastatur: Links/Rechts verstellen um genau einen 50-ms-Schritt.
                    .onPreviewKeyEvent { event ->
                        val delta = when (event.nativeKeyEvent.keyCode) {
                            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> -STEP_MS
                            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> STEP_MS
                            else -> return@onPreviewKeyEvent false
                        }
                        if (event.type == KeyEventType.KeyDown) apply(value + delta)
                        true
                    },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassButton(onClick = { apply(value - STEP_MS) }, style = GlassButtonStyle.Secondary) { Text(stringResource(R.string.playerui_audio_delay_minus)) }
                GlassButton(onClick = { apply(0) }) { Text(stringResource(R.string.playerui_reset)) }
                GlassButton(onClick = { apply(value + STEP_MS) }, style = GlassButtonStyle.Secondary) { Text(stringResource(R.string.playerui_audio_delay_plus)) }
            }
            if (onNightModeChange != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .c0reFocusIndication(shape = MaterialTheme.shapes.small, focusedScale = 1f)
                        .clip(MaterialTheme.shapes.small)
                        .toggleable(value = nightMode, role = Role.Switch, onValueChange = onNightModeChange)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.playerui_night_mode), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.playerui_night_mode_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    GlassSwitch(checked = nightMode, onCheckedChange = null)
                }
            }
            Text(
                stringResource(R.string.playerui_audio_delay_range),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    }
}
