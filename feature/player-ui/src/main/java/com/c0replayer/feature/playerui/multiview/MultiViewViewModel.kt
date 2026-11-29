package com.c0replayer.feature.playerui.multiview

import com.c0replayer.core.common.text.UiText
import com.c0replayer.feature.playerui.R
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ContentResolver
import com.c0replayer.core.player.multiview.MultiViewController
import com.c0replayer.core.player.multiview.MultiViewState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel as EventChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(UnstableApi::class)
@HiltViewModel
class MultiViewViewModel @Inject constructor(
    private val controller: MultiViewController,
    private val liveRepository: LiveRepository,
    private val contentResolver: ContentResolver,
) : ViewModel() {

    val state: StateFlow<MultiViewState> = controller.state

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** Sichtbare Sender, gefiltert nach Suchbegriff (Name oder Kanalnummer). */
    val channels: StateFlow<List<Channel>> = combine(liveRepository.visibleChannels(), _query) { all, q ->
        filterChannels(all, q)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _openingSlot = MutableStateFlow<Int?>(null)
    val openingSlot: StateFlow<Int?> = _openingSlot.asStateFlow()

    private val _messages = EventChannel<UiText>(EventChannel.BUFFERED)
    val messages: Flow<UiText> = _messages.receiveAsFlow()

    fun setQuery(value: String) {
        _query.value = value
    }

    fun open(slot: Int, channel: Channel) {
        viewModelScope.launch {
            _openingSlot.value = slot
            try {
                val stream = contentResolver.resolvePlayback(channel.sourceId, channel.streamUrl)
                if (stream == null) {
                    _messages.send(UiText.of(R.string.playerui_multiview_unresolvable, channel.name))
                    return@launch
                }
                controller.open(slot, channel.name, stream.url, stream.userAgent, stream.referrer)
            } finally {
                _openingSlot.value = null
            }
        }
    }

    fun focusAudio(slot: Int) = controller.focusAudio(slot)
    fun close(slot: Int) = controller.close(slot)
    fun releaseAll() = controller.releaseAll()

    companion object {
        fun filterChannels(all: List<Channel>, query: String): List<Channel> {
            val q = query.trim()
            if (q.isEmpty()) return all
            return all.filter { it.name.contains(q, ignoreCase = true) || it.number?.toString() == q }
        }
    }
}
