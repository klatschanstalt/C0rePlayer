package com.c0replayer.core.data.profile

import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.datastore.ParentalSession
import com.c0replayer.core.datastore.PinCheck
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Zentrale Quelle der unsichtbaren Kategorie-IDs (Kinderprofil, „Gesperrte Kategorien ausblenden“).
 *
 * Der Sitzungs-Entsperrzustand ist der PIN-Tresor der [ParentalSession] (nur im Speicher, beim Prozessende
 * zurückgesetzt): Eine Entsperrung per PIN gilt damit einheitlich für das Sperr-Schloss und das Ausblenden.
 */
@Singleton
class HiddenCategories @Inject constructor(
    liveRepository: LiveRepository,
    profileRepository: ProfileRepository,
    preferences: UserPreferencesRepository,
    private val session: ParentalSession,
) {
    private val source = Inputs(
        lockedIds = liveRepository.lockedCategoryIds(),
        profile = profileRepository.activeProfile,
        hideLocked = preferences.preferences.map { it.hideLockedCategories }.distinctUntilChanged(),
        unlocked = session.unlocked,
    )

    /** Aktuell unsichtbare Kategorie-IDs. */
    val ids: Flow<Set<Long>> = source.hiddenIds()

    /** `true`, solange die gesperrten Kategorien per PIN für diese Sitzung freigegeben sind. */
    val unlocked: StateFlow<Boolean> get() = session.unlocked

    suspend fun unlock(pin: String): PinCheck = session.unlock(pin)

    fun lock() = session.lock()

    /** Eingaben der Berechnung; getrennt, damit sie ohne Android/Room testbar ist. */
    class Inputs(
        val lockedIds: Flow<Set<Long>>,
        val profile: Flow<Profile?>,
        val hideLocked: Flow<Boolean>,
        val unlocked: Flow<Boolean>,
    ) {
        fun hiddenIds(): Flow<Set<Long>> = combine(lockedIds, profile, hideLocked, unlocked) { ids, p, hide, open ->
            ProfileFilter.hiddenCategoryIds(ids, p, hide, open)
        }.distinctUntilChanged()
    }
}
