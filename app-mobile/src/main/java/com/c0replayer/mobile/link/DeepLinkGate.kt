package com.c0replayer.mobile.link

import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.datastore.ParentalSession
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Prüft einen geparsten Deep Link gegen Datenbestand und Kindersicherung, bevor navigiert wird. Unbekannte Sender und
 * gesperrte Inhalte ergeben `null` (Link wird ignoriert). VOD-Links prüft [com.c0replayer.feature.vod] selbst (Detail sperrt).
 */
class DeepLinkGate @Inject constructor(
    private val liveRepository: LiveRepository,
    private val profileRepository: ProfileRepository,
    private val parentalSession: ParentalSession,
) {
    suspend fun resolve(link: DeepLink): DeepLink? = when (link) {
        is DeepLink.Channel -> {
            val channel = liveRepository.getChannel(link.id)
            if (channel == null) {
                null
            } else {
                val allowed = DeepLinkPolicy.isChannelAllowed(
                    categoryId = channel.categoryId,
                    lockedIds = liveRepository.lockedCategoryIds().first(),
                    pinUnlocked = parentalSession.unlocked.value,
                    profile = profileRepository.activeProfile.first(),
                )
                link.takeIf { allowed }
            }
        }
        else -> link
    }
}
