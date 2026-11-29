package com.c0replayer.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SourceType(val supportsLive: Boolean, val supportsVod: Boolean) {
    M3U(supportsLive = true, supportsVod = true),
    XTREAM(supportsLive = true, supportsVod = true),
    PLEX(supportsLive = false, supportsVod = true),
    JELLYFIN(supportsLive = true, supportsVod = true),
    EMBY(supportsLive = true, supportsVod = true),
    STREMIO(supportsLive = false, supportsVod = true),
}

/**
 * Konfiguration einer vom Benutzer hinzugefügten Quelle (BYOC).
 * Geheimnisse (Passwörter, Tokens) liegen NICHT hier, sondern verschlüsselt im DataStore (`SourceCredentials`).
 */
@Serializable
data class SourceConfig(
    val id: Long = 0,
    val name: String,
    val type: SourceType,
    val url: String,
    val username: String? = null,
    val epgUrl: String? = null,
    val userAgent: String? = null,
    val epgOffsetMinutes: Int = 0,
    val enabled: Boolean = true,
    val sortOrder: Int = 0,
    val lastSyncedAt: Long? = null,
    val createdAt: Long = 0,
)

/** Sensible Zugangsdaten einer Quelle; werden ausschließlich verschlüsselt persistiert. */
@Serializable
data class SourceCredentials(
    val password: String? = null,
    val accessToken: String? = null,
    val userId: String? = null,
) {
    override fun toString(): String = "SourceCredentials(***)"
}
