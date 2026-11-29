package com.c0replayer.feature.livetv

import com.c0replayer.core.datastore.ParentalControl
import com.c0replayer.core.datastore.PinCheck
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * PIN-Tresor für gesperrte Kategorien. Nach erfolgreicher PIN-Eingabe bleiben gesperrte Inhalte für die
 * laufende App-Sitzung sichtbar, bis der Benutzer sie wieder sperrt.
 */
@Singleton
class ParentalSession @Inject constructor(
    private val parentalControl: ParentalControl,
) {
    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    val isPinSet = parentalControl.isPinSet

    suspend fun unlock(pin: String): PinCheck {
        val result = parentalControl.verify(pin)
        if (result == PinCheck.Success || result == PinCheck.NoPinSet) _unlocked.value = true
        return result
    }

    fun lock() {
        _unlocked.value = false
    }
}
