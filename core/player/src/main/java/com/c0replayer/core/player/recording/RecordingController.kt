package com.c0replayer.core.player.recording

import androidx.media3.common.util.UnstableApi
import android.content.Context
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Startet/stoppt Aufnahmen über den [RecordingService] und hält fest, welche Sender gerade aufgenommen
 * werden (für den Aufnahme-Button im Player).
 */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
@Singleton
class RecordingController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val _active = MutableStateFlow<Map<Long, String>>(emptyMap())

    /** Laufende Aufnahmen: Sender-ID → Aufnahme-ID. */
    val active: StateFlow<Map<Long, String>> = _active.asStateFlow()

    fun start(request: RecordingRequest) {
        ContextCompat.startForegroundService(context, RecordingService.startIntent(context, request))
    }

    fun stop(recordingId: String) {
        context.startService(RecordingService.stopIntent(context, recordingId))
    }

    fun stopChannel(channelId: Long) {
        _active.value[channelId]?.let(::stop)
    }

    internal fun onStarted(channelId: Long, recordingId: String) = _active.update { it + (channelId to recordingId) }

    internal fun onFinished(channelId: Long, recordingId: String) =
        _active.update { current -> if (current[channelId] == recordingId) current - channelId else current }
}
