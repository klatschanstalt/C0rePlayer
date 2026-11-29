package com.c0replayer.feature.playerui.gesture

import com.c0replayer.core.model.Channel

/** Reine Logik für den schnellen Senderwechsel (rundläufig über die sichtbare Senderliste). */
object ChannelZap {
    /** Nachbarsender von [currentId] in Richtung [step]; `null`, wenn kein Wechsel möglich ist. */
    fun neighbor(channels: List<Channel>, currentId: Long, step: Int): Channel? {
        if (step == 0 || channels.size < 2) return null
        val index = channels.indexOfFirst { it.id == currentId }
        if (index < 0) return channels.first()
        return channels[Math.floorMod(index + step, channels.size)]
    }

    fun label(channel: Channel): String = listOfNotNull(channel.number?.toString(), channel.name).joinToString("  ")
}
