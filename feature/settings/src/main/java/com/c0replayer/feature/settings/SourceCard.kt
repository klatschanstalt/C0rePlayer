package com.c0replayer.feature.settings

import androidx.annotation.StringRes
import com.c0replayer.core.data.sync.SyncPhase

@StringRes
internal fun phaseLabel(phase: SyncPhase): Int = when (phase) {
    SyncPhase.CONNECTING -> R.string.settings_phase_connecting
    SyncPhase.CHANNELS -> R.string.settings_phase_channels
    SyncPhase.MOVIES -> R.string.settings_phase_movies
    SyncPhase.SERIES -> R.string.settings_phase_series
    SyncPhase.EPG -> R.string.settings_phase_epg
    SyncPhase.CLEANUP -> R.string.settings_phase_cleanup
}
