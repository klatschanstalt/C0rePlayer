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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class DownloadsUiState(
    val isLoading: Boolean = true,
    val downloads: List<OfflineDownload> = emptyList(),
) {
    val hasActive: Boolean get() = downloads.any { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.QUEUED }
    val hasPaused: Boolean get() = downloads.any { it.state == DownloadState.PAUSED }
}

@AndroidXOptIn(UnstableApi::class)
@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloadManager: OfflineDownloadManager,
) : ViewModel() {

    val uiState: StateFlow<DownloadsUiState> = downloadManager.downloads
        .map { list -> DownloadsUiState(isLoading = false, downloads = list.sortedByDescending { it.createdAt }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    fun remove(download: OfflineDownload) = downloadManager.remove(download.id)

    fun pauseAll() = downloadManager.pauseAll()

    fun resumeAll() = downloadManager.resumeAll()
}
