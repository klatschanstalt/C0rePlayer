package com.c0replayer.feature.livetv.epg

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.c0replayer.core.designsystem.focus.c0reFocusIndication
import com.c0replayer.core.designsystem.theme.C0reTheme
import com.c0replayer.feature.livetv.R
import java.time.format.DateTimeFormatter

/**
 * Kopfzeile des TV-Guides: Tages-Chips (Gestern … +7 Tage) und „Jetzt“-Taste. [selectedIndex] folgt dem
 * sichtbaren Bereich des Rasters; Antippen eines Chips springt im Raster zu diesem Tag.
 */
@Composable
fun EpgDayBar(
    days: List<EpgDay>,
    selectedIndex: Int,
    onSelectDay: (EpgDay) -> Unit,
    onNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale) }
    val chipShape = MaterialTheme.shapes.small
    val rowState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) rowState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = C0reTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LazyRow(
            state = rowState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = C0reTheme.spacing.m, vertical = C0reTheme.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(C0reTheme.spacing.s),
        ) {
            itemsIndexed(days, key = { _, day -> day.startMs }) { index, day ->
                val label = when (day.offset) {
                    -1 -> stringResource(R.string.livetv_epg_yesterday)
                    0 -> stringResource(R.string.livetv_epg_today)
                    1 -> stringResource(R.string.livetv_epg_tomorrow)
                    else -> dateFormat.format(day.date)
                }
                FilterChip(
                    selected = index == selectedIndex,
                    onClick = { onSelectDay(day) },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.c0reFocusIndication(shape = chipShape),
                )
            }
        }
        FilledTonalButton(onClick = onNow, modifier = Modifier.c0reFocusIndication(shape = MaterialTheme.shapes.extraLarge)) {
            Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.livetv_epg_now), modifier = Modifier.padding(start = C0reTheme.spacing.s))
        }
    }
}
