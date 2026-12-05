package com.c0replayer.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ContentKind { LIVE, MOVIE, SERIES }

@Serializable
data class Category(
    val id: Long,
    val sourceId: Long,
    val remoteId: String,
    val name: String,
    val customName: String? = null,
    val kind: ContentKind,
    val sortOrder: Int = 0,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
) {
    val displayName: String get() = customName?.takeIf { it.isNotBlank() } ?: name
}

@Serializable
enum class CatchupType { NONE, DEFAULT, APPEND, SHIFT, FLUSSONIC, XTREAM }

@Serializable
data class Channel(
    val id: Long,
    val sourceId: Long,
    val categoryId: Long? = null,
    val remoteId: String,
    val name: String,
    val number: Int? = null,
    val logoUrl: String? = null,
    val streamUrl: String,
    val epgChannelId: String? = null,
    val groupTitle: String? = null,
    val catchupType: CatchupType = CatchupType.NONE,
    val catchupDays: Int = 0,
    val catchupSource: String? = null,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val sortOrder: Int = 0,
    /** Pro-Eintrag-Header aus der Playlist (`#EXTVLCOPT`/`http-user-agent`); haben Vorrang vor der Quelle. */
    val userAgent: String? = null,
    val referrer: String? = null,
) {
    val hasCatchup: Boolean get() = catchupType != CatchupType.NONE && catchupDays > 0
}

@Serializable
data class EpgProgram(
    val id: Long = 0,
    val sourceId: Long,
    val epgChannelId: String,
    val startMs: Long,
    val endMs: Long,
    val title: String,
    val subtitle: String? = null,
    val description: String? = null,
    val category: String? = null,
    val iconUrl: String? = null,
    val episodeNum: String? = null,
    val isSportEvent: Boolean = false,
    val isLive: Boolean = false,
) {
    val durationMs: Long get() = endMs - startMs
    fun isAiringAt(nowMs: Long): Boolean = nowMs in startMs until endMs
}

/** Ein Sendungs-Event inkl. Sender, z. B. für Live-Sport-Carousels auf dem Startbildschirm. */
@Serializable
data class ChannelProgram(
    val channel: Channel,
    val program: EpgProgram,
)

@Serializable
data class Reminder(
    val id: Long = 0,
    val programId: Long,
    val channelId: Long,
    val title: String,
    val channelName: String,
    val startMs: Long,
)
