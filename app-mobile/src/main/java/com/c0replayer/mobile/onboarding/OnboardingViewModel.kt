package com.c0replayer.mobile.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.c0replayer.core.database.repository.SourceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Verbindet Onboarding-Status und Quellenanzahl (gleiche Quelle wie „keine Quellen“ auf dem Startbildschirm). */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val store: OnboardingStore,
    sources: SourceRepository,
) : ViewModel() {

    val state: StateFlow<OnboardingState> = combine(store.seen, sources.sources().map { it.size }) { seen, count -> seen to count }
        .onEach { (seen, count) -> if (OnboardingDecision.shouldMarkSeenSilently(seen, count)) store.markSeen() }
        .map { (seen, count) -> OnboardingDecision.decide(seen, count) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnboardingState.Loading)

    fun markSeen() {
        viewModelScope.launch { store.markSeen() }
    }
}
