package com.c0replayer.mobile.link

import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProfileFilter
import java.net.URLDecoder

/** Ziele der Deep Links (`c0replayer://…`). */
sealed interface DeepLink {
    data class Channel(val id: Long) : DeepLink
    data class Vod(val id: Long) : DeepLink
    data class Search(val query: String?) : DeepLink
    data object LiveTv : DeepLink
}

/** Reiner Parser/Builder für das Schema `c0replayer://` (JVM-testbar). Ungültiges ergibt `null`. */
object DeepLinks {
    const val SCHEME = "c0replayer"
    private const val PREFIX = "$SCHEME://"
    private const val MAX_QUERY_LENGTH = 200

    fun channelUri(id: Long): String = "${PREFIX}channel/$id"
    fun vodUri(id: Long): String = "${PREFIX}vod/$id"
    fun liveTvUri(): String = "${PREFIX}livetv"
    fun searchUri(): String = "${PREFIX}search"

    fun parse(raw: String?): DeepLink? {
        val text = raw?.trim().orEmpty()
        if (text.length > 2_000 || !text.startsWith(PREFIX, ignoreCase = true)) return null
        val withoutFragment = text.substring(PREFIX.length).substringBefore('#')
        val path = withoutFragment.substringBefore('?')
        val query = if ('?' in withoutFragment) withoutFragment.substringAfter('?') else null
        val segments = path.trim('/').split('/')
        return when (segments.first().lowercase()) {
            "channel" -> idOf(segments)?.let { DeepLink.Channel(it) }
            "vod" -> idOf(segments)?.let { DeepLink.Vod(it) }
            "livetv" -> if (segments.size == 1) DeepLink.LiveTv else null
            "search" -> if (segments.size == 1) DeepLink.Search(queryParam(query, "q")) else null
            else -> null
        }
    }

    private fun idOf(segments: List<String>): Long? =
        if (segments.size == 2) segments[1].toLongOrNull()?.takeIf { it > 0 } else null

    private fun queryParam(query: String?, name: String): String? {
        if (query.isNullOrEmpty()) return null
        val value = query.split('&').firstNotNullOfOrNull { pair ->
            if (pair.substringBefore('=') == name) pair.substringAfter('=', "") else null
        } ?: return null
        val decoded = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrNull() ?: return null
        return decoded.trim().take(MAX_QUERY_LENGTH).ifEmpty { null }
    }
}

/** Zugriffsregeln für Deep Links und Launcher-Oberflächen (reine Funktionen). */
object DeepLinkPolicy {
    /**
     * Sender-Link: Kinderprofil blockiert gesperrte Kategorien; sonst bleiben PIN-gesperrte Kategorien
     * zu, solange der PIN-Tresor nicht entsperrt ist.
     */
    fun isChannelAllowed(categoryId: Long?, lockedIds: Set<Long>, pinUnlocked: Boolean, profile: Profile?): Boolean {
        if (ProfileFilter.isBlocked(categoryId, lockedIds, profile)) return false
        return pinUnlocked || categoryId == null || categoryId !in lockedIds
    }

    /** Launcher-Oberflächen (Shortcuts, Widget) zeigen nie Sender gesperrter Kategorien. */
    fun isChannelListable(categoryId: Long?, lockedIds: Set<Long>): Boolean =
        categoryId == null || categoryId !in lockedIds
}
