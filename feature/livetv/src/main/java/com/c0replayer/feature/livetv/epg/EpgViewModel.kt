package com.c0replayer.feature.livetv.epg

import com.c0replayer.core.datastore.ParentalSession
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.common.time.TimeFormat
import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.database.repository.ReminderRepository
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.feature.livetv.LiveTvProfileFilter
import com.c0replayer.feature.livetv.reminder.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val MINUTE_MS = 60_000L

/**
 * Liefert sofort die aktuelle Zeit und danach jeweils zum Beginn jeder vollen Minute erneut.
 * Die Zeitquelle ist injizierbar, damit der Takt mit virtueller Zeit testbar ist.
 */
internal fun minuteTicks(nowMs: () -> Long): Flow<Long> = flow {
    while (true) {
        val current = nowMs()
        emit(current)
        delay(MINUTE_MS - Math.floorMod(current, MINUTE_MS))
    }
}

data class EpgRequest(val epgIds: List<String>, val startMs: Long, val endMs: Long)

@OptIn(FlowPreview::class)
@HiltViewModel
class EpgViewModel @Inject constructor(
    private val liveRepository: LiveRepository,
    reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    parentalSession: ParentalSession,
    private val clock: Clock,
    profileRepository: ProfileRepository,
) : ViewModel() {

    /**
     * Aktuelle Zeit fuer Jetzt-Linie und "laeuft gerade"-Hervorhebung. Tickt auf volle Minuten ausgerichtet,
     * aber nur solange die UI sammelt (WhileSubscribed) - im Hintergrund laeuft kein Timer.
     */
    val now: StateFlow<Long> = minuteTicks(clock::nowMs)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), clock.nowMs())

    /** Exakte Zeit fuer einmalige Entscheidungen (z. B. Klick auf eine Sendung). */
    fun currentTimeMs(): Long = clock.nowMs()

    val timelineStartMs: Long = TimeFormat.floorToSlot(clock.nowMs() - DAY_MS, 30)
    val timelineEndMs: Long = timelineStartMs + 8 * DAY_MS

    /** Sichtbare Sender; `null`, bis die Datenbank erstmals geliefert hat (UI zeigt dann Skeleton statt „leer“). */
    val loadedChannels: StateFlow<List<Channel>?> = combine(
        liveRepository.visibleChannels(),
        liveRepository.lockedCategoryIds(),
        parentalSession.unlocked,
        profileRepository.activeProfile,
    ) { channels, locked, unlocked, profile ->
        val base = if (unlocked || locked.isEmpty()) channels else channels.filter { it.categoryId !in locked }
        LiveTvProfileFilter.channels(base, ProfileFilter.hiddenCategoryIds(locked, profile))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val reminders: StateFlow<Set<Long>> = reminderRepository.programIdsWithReminder()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _programs = MutableStateFlow<Map<String, List<EpgProgram>>>(emptyMap())
    val programs: StateFlow<Map<String, List<EpgProgram>>> = _programs.asStateFlow()

    /** Bereits geladene Blöcke "epgId|blockIndex", damit beim Scrollen nichts doppelt geladen wird. */
    private val loadedBlocks = LinkedHashSet<String>()
    private val viewport = MutableStateFlow<EpgRequest?>(null)

    init {
        viewModelScope.launch {
            viewport.filterNotNull().debounce(120).collectLatest(::load)
        }
    }

    /** Wird vom Raster bei Änderungen der sichtbaren Zeilen bzw. des Zeit-Chunks aufgerufen. */
    fun onViewportChanged(firstRow: Int, lastRow: Int, startMs: Long, endMs: Long) {
        val list = loadedChannels.value.orEmpty()
        if (list.isEmpty()) return
        val from = (firstRow - ROW_PREFETCH).coerceAtLeast(0)
        val to = (lastRow + ROW_PREFETCH).coerceAtMost(list.lastIndex)
        if (from > to) return
        val ids = list.subList(from, to + 1).mapNotNull { it.epgChannelId }.distinct()
        viewport.value = EpgRequest(ids, startMs - BLOCK_MS / 2, endMs + BLOCK_MS / 2)
    }

    private suspend fun load(request: EpgRequest) {
        val firstBlock = Math.floorDiv(request.startMs - timelineStartMs, BLOCK_MS)
        val lastBlock = Math.floorDiv(request.endMs - timelineStartMs, BLOCK_MS)
        for (block in firstBlock..lastBlock) {
            val missing = request.epgIds.filter { "$it|$block" !in loadedBlocks }
            if (missing.isEmpty()) continue
            val blockStart = timelineStartMs + block * BLOCK_MS
            val loaded = liveRepository.programsInWindow(missing, blockStart, blockStart + BLOCK_MS)
            missing.forEach { loadedBlocks += "$it|$block" }
            merge(loaded)
        }
        trimCache()
    }

    private fun merge(loaded: Map<String, List<EpgProgram>>) {
        if (loaded.isEmpty()) return
        val current = _programs.value.toMutableMap()
        loaded.forEach { (id, list) ->
            val existing = current[id].orEmpty()
            current[id] = (existing + list).distinctBy { it.id }.sortedBy { it.startMs }
        }
        _programs.value = current
    }

    /** Begrenzt den Speicher: Bei sehr vielen geladenen Blöcken werden die ältesten verworfen. */
    private fun trimCache() {
        if (loadedBlocks.size <= MAX_BLOCKS) return
        loadedBlocks.clear()
        val keep = viewport.value?.epgIds?.toSet().orEmpty()
        _programs.value = _programs.value.filterKeys { it in keep }
        viewport.value?.let { request ->
            val firstBlock = Math.floorDiv(request.startMs - timelineStartMs, BLOCK_MS)
            val lastBlock = Math.floorDiv(request.endMs - timelineStartMs, BLOCK_MS)
            keep.forEach { id -> for (b in firstBlock..lastBlock) loadedBlocks += "$id|$b" }
        }
    }

    fun toggleReminder(channel: Channel, program: EpgProgram) {
        viewModelScope.launch { reminderScheduler.toggle(channel, program) }
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val BLOCK_MS = 6 * 60 * 60 * 1000L
        const val ROW_PREFETCH = 12
        const val MAX_BLOCKS = 4_000
    }
}
