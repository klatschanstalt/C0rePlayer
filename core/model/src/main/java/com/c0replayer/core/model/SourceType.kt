package com.c0replayer.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SourceType {
    M3U,
    XTREAM,
    PLEX,
    JELLYFIN,
    EMBY,
    STREMIO
}
