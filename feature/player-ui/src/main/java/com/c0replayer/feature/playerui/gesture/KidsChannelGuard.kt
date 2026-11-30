package com.c0replayer.feature.playerui.gesture

import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter

/** Reine Kinderprofil-Regeln fuer Live-Sender im Player (gesperrte Kategorien sind nicht abspielbar). */
object KidsChannelGuard {
    /** Kinderprofil: Sender gesperrter Kategorien werden aus der Zap-Liste entfernt (auch bei entsperrtem Tresor). */
    fun filter(channels: List<Channel>, lockedIds: Set<Long>, profile: Profile?): List<Channel> {
        val hidden = ProfileFilter.hiddenCategoryIds(lockedIds, profile)
        return if (hidden.isEmpty()) channels else channels.filter { it.categoryId !in hidden }
    }

    fun isBlocked(channel: Channel, lockedIds: Set<Long>, profile: Profile?): Boolean =
        ProfileFilter.isBlocked(channel.categoryId, lockedIds, profile)
}
