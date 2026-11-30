package com.c0replayer.core.data.profile

import com.c0replayer.core.database.repository.ActiveProfileIdSource
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Stellt dem Datenbank-Modul die ID des aktiven Profils bereit. */
@Singleton
class ProfileRepositoryActiveIdSource @Inject constructor(
    profileRepository: ProfileRepository,
) : ActiveProfileIdSource {
    override val activeProfileId: Flow<Long> = profileRepository.activeProfile.map { it.id }
}
