package com.c0replayer.feature.livetv.epg

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import com.c0replayer.core.designsystem.component.GlassButton
import com.c0replayer.core.designsystem.component.GlassButtonStyle
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.component.EmptyState
import com.c0replayer.core.designsystem.component.SkeletonBox
import com.c0replayer.core.designsystem.glass.rememberGlassState
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.feature.livetv.CenteredState
import com.c0replayer.feature.livetv.R
import java.time.Instant
import java.time.ZoneId

/**
 * Zustandsloser TV-Guide: Glas-Kopfzeile mit Datumswähler und „Jetzt“, darunter das EPG-Raster.
 * Lade- und Leerzustand werden getrennt dargestellt (leer erst, wenn wirklich keine Sender da sind).
 */
@Composable
fun EpgContent(
    channels: List<Channel>,
    isLoading: Boolean,
    programs: Map<String, List<EpgProgram>>,
    reminders: Set<Long>,
    timelineStartMs: Long,
    timelineEndMs: Long,
    nowMs: Long,
    onViewportChanged: (firstRow: Int, lastRow: Int, startMs: Long, endMs: Long) -> Unit,
    onProgramClick: (Channel, EpgProgram) -> Unit,
    onProgramLongClick: (Channel, EpgProgram) -> Unit,
    onChannelClick: (Channel) -> Unit,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    when {
        isLoading -> EpgSkeleton(modifier)
        channels.isEmpty() -> CenteredState {
            EmptyState(
                title = stringResource(R.string.livetv_empty_title),
                message = stringResource(R.string.livetv_no_channels),
                icon = Icons.Outlined.CalendarMonth,
            )
        }
        else -> {
            val gridState = rememberEpgGridState()
            // Echter Blur nur, wenn das Theme ihn erlaubt; sonst deckende Glas-Fallback-Fläche ohne Haze-Quelle.
            val glassState = if (C0reTheme.glass.blurEnabled) rememberGlassState() else null
            // Tage werden pro Kalendertag neu berechnet, nicht bei jedem Minutentakt.
            val dayKey = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
            val days = remember(dayKey, timelineStartMs, timelineEndMs, zone) {
                EpgDays.days(nowMs, timelineStartMs, timelineEndMs, zone)
            }
            val selectedIndex by remember(days, nowMs) {
                derivedStateOf { EpgDays.indexAt(days, gridState.centerTimeMs ?: nowMs) }
            }
            Box(modifier.fillMaxSize()) {
            EpgGrid(
                channels = channels,
                programs = programs,
                reminders = reminders,
                timelineStartMs = timelineStartMs,
                timelineEndMs = timelineEndMs,
                nowMs = nowMs,
                onViewportChanged = onViewportChanged,
                onProgramClick = onProgramClick,
                onProgramLongClick = onProgramLongClick,
                onChannelClick = onChannelClick,
                state = gridState,
                glassState = glassState,
                modifier = Modifier.fillMaxSize(),
                header = {
                    EpgDayBar(
                        days = days,
                        selectedIndex = selectedIndex,
                        onSelectDay = { day -> gridState.jumpTo(EpgDays.jumpTarget(day, nowMs, zone, timelineStartMs, timelineEndMs)) },
                    )
                },
            )
            GlassButton(
                onClick = { gridState.jumpTo(nowMs) },
                style = GlassButtonStyle.Secondary,
                leadingIcon = Icons.Filled.AccessTime,
                modifier = Modifier.align(Alignment.BottomEnd).padding(C0reTheme.spacing.m).navigationBarsPadding(),
            ) { Text(stringResource(R.string.livetv_epg_now)) }
            }
        }
    }
}

@Composable
private fun EpgSkeleton(modifier: Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(C0reTheme.spacing.s),
        verticalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
    ) {
        SkeletonBox(Modifier.fillMaxWidth().height(40.dp), shape = MaterialTheme.shapes.small)
        repeat(SKELETON_ROWS) {
            SkeletonBox(Modifier.fillMaxWidth().height(64.dp), shape = MaterialTheme.shapes.small)
        }
    }
}

private const val SKELETON_ROWS = 7
