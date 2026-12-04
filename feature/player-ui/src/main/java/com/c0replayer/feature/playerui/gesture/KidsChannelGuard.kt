package com.c0replayer.feature.playerui.gesture

import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter

/** Reine Kinderprofil-Regeln fuer Live-Sender im Player (gesperrte Kategorien sind nicht abspielbar). */
object KidsChannelGuard {
    /** Sender unsichtbarer Kategorien ([hidden], siehe `HiddenCategories`) werden aus der Zap-Liste entfernt. */
    fun filter(channels: List<Channel>, hidden: Set<Long>): List<Channel> {
        return if (hidden.isEmpty()) channels else channels.filter { it.categoryId !in hidden }
    }

    fun isBlocked(channel: Channel, lockedIds: Set<Long>, profile: Profile?): Boolean =
        ProfileFilter.isBlocked(channel.categoryId, lockedIds, profile)
}
