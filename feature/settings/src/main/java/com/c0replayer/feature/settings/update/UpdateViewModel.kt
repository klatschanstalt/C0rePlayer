package com.c0replayer.feature.settings.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.c0replayer.core.datastore.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updater: AppUpdater,
    preferences: UserPreferencesRepository,
) : ViewModel() {
    val status: StateFlow<UpdateStatus> = updater.status
    val autoCheck: StateFlow<Boolean> = preferences.preferences.map { it.autoUpdateCheck }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val currentVersion: String get() = updater.currentVersion

    fun check() = updater.check(manual = true)
    fun autoCheckIfDue() = updater.check(manual = false)
    fun downloadAndInstall() = updater.downloadAndInstall()
    fun dismiss() = updater.dismiss()
    fun setAutoCheck(enabled: Boolean) {
        viewModelScope.launch { updater.setAutoCheck(enabled) }
    }
}
