package com.c0replayer.feature.vod

import androidx.annotation.OptIn as AndroidXOptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.OfflineDownload
import com.c0replayer.core.player.download.OfflineDownloadManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import com.c0replayer.core.player.recording.Recording
import com.c0replayer.core.player.recording.RecordingController
import com.c0replayer.core.player.recording.RecordingStore
import kotlinx.coroutines.flow.stateIn

data class DownloadsUiState(
    val isLoading: Boolean = true,
    val downloads: List<OfflineDownload> = emptyList(),
    /** Lokale Aufnahmen (neueste zuerst). */
    val recordings: List<Recording> = emptyList(),
) {
    val isEmpty: Boolean get() = downloads.isEmpty() && recordings.isEmpty()

    val hasActive: Boolean get() = downloads.any { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.QUEUED }
    val hasPaused: Boolean get() = downloads.any { it.state == DownloadState.PAUSED }
}

@AndroidXOptIn(UnstableApi::class)
@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloadManager: OfflineDownloadManager,
    private val recordingStore: RecordingStore,
    private val recordingController: RecordingController,
) : ViewModel() {

    val uiState: StateFlow<DownloadsUiState> = combine(downloadManager.downloads, recordingStore.recordings) { list, recordings ->
        DownloadsUiState(isLoading = false, downloads = list.sortedByDescending { it.createdAt }, recordings = recordings)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    init {
        // Aufnahmen vom Datenträger einlesen; laufende bleiben im Status „läuft“.
        viewModelScope.launch { recordingStore.refresh(recordingController.active.value.values.toSet()) }
    }

    fun deleteRecording(recording: Recording) {
        viewModelScope.launch { recordingStore.delete(recording.id) }
    }

    fun stopRecording(recording: Recording) = recordingController.stop(recording.id)

    fun remove(download: OfflineDownload) = downloadManager.remove(download.id)

    fun pauseAll() = downloadManager.pauseAll()

    fun resumeAll() = downloadManager.resumeAll()
}
