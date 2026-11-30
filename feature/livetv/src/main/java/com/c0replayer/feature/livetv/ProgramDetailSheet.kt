package com.c0replayer.feature.livetv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.common.time.LocalizedTimeFormat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProgramDetailSheet(
    channel: Channel,
    program: EpgProgram,
    nowMs: Long,
    hasReminder: Boolean,
    onWatch: () -> Unit,
    onCatchup: () -> Unit,
    onToggleReminder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val airing = program.isAiringAt(nowMs)
    val past = program.endMs <= nowMs
    val future = program.startMs > nowMs
    val catchupAvailable = past && channel.hasCatchup && nowMs - program.startMs <= channel.catchupDays * 86_400_000L
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { LocalizedTimeFormat.dateTime(locale) }
    val timeFormat = remember(locale) { LocalizedTimeFormat.time(locale) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text(channel.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(program.title, style = MaterialTheme.typography.headlineSmall)
            program.subtitle?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
            Spacer(Modifier.height(4.dp))
            Text(
                "${LocalizedTimeFormat.format(format, program.startMs)} – ${LocalizedTimeFormat.format(timeFormat, program.endMs)}" +
                    listOfNotNull(program.episodeNum, program.category).joinToString(prefix = "  ·  ", separator = "  ·  ").takeIf {
                        program.episodeNum != null || program.category != null
                    }.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            program.description?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(20.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (airing) {
                    Button(onClick = onWatch, modifier = Modifier.c0reFocusIndication(shape = MaterialTheme.shapes.extraLarge)) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.livetv_watch_live))
                    }
                }
                if (catchupAvailable) {
                    Button(onClick = onCatchup, modifier = Modifier.c0reFocusIndication(shape = MaterialTheme.shapes.extraLarge)) {
                        Icon(Icons.Filled.History, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.livetv_watch_catchup))
                    }
                }
                if (future) {
                    OutlinedButton(onClick = onToggleReminder, modifier = Modifier.c0reFocusIndication(shape = MaterialTheme.shapes.extraLarge)) {
                        Icon(if (hasReminder) Icons.Filled.NotificationsOff else Icons.Filled.Notifications, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(if (hasReminder) R.string.livetv_reminder_remove else R.string.livetv_reminder_add))
                    }
                }
                if (past && !catchupAvailable) {
                    Text(stringResource(R.string.livetv_no_catchup), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
