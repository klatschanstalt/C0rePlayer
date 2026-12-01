package com.c0replayer.core.data.profile

import com.c0replayer.core.model.Profile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Offene PIN-Abfrage beim Profilwechsel; [result] ist PinRequired, WrongPin oder LockedOut. */
data class ProfilePinPrompt(val targetId: Long, val result: ProfileResult)

/** Reine Entscheidung (JVM-testbar): braucht das Ergebnis eines Wechsels eine PIN-Eingabe? */
object ProfileSwitchLogic {
    fun promptFor(targetId: Long, result: ProfileResult): ProfilePinPrompt? = when (result) {
        ProfileResult.PinRequired, is ProfileResult.WrongPin, is ProfileResult.LockedOut -> ProfilePinPrompt(targetId, result)
        else -> null
    }
}

/**
 * Kleiner ViewModel-Baustein für den Profilwechsel in den Top-Bars: Profilliste, aktives Profil und
 * PIN-Abfrage. Inhalte (Kinderfilter) aktualisieren sich über `ProfileRepository.activeProfile`.
 */
class ProfileSwitchController(private val repository: ProfileRepository, private val scope: CoroutineScope) {
    val profiles: StateFlow<List<Profile>> =
        repository.profiles.stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val active: StateFlow<Profile?> =
        repository.activeProfile.stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    private val _prompt = MutableStateFlow<ProfilePinPrompt?>(null)
    val prompt: StateFlow<ProfilePinPrompt?> = _prompt.asStateFlow()

    fun switchTo(id: Long, pin: String? = null) {
        scope.launch {
            _prompt.value = ProfileSwitchLogic.promptFor(id, repository.switchTo(id, pin))
        }
    }

    fun dismissPrompt() {
        _prompt.value = null
    }
}
