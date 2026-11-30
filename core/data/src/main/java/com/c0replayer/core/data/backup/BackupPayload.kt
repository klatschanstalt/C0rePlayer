package com.c0replayer.core.data.backup

import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Quelle samt Zugangsdaten. [ref] ist die alte Quell-ID und dient nur der Zuordnung innerhalb der Datei. */
@Serializable
data class BackupSource(val ref: Long, val config: SourceConfig, val credentials: SourceCredentials? = null) {
    override fun toString(): String = "BackupSource(ref=$ref)"
}

/** Benutzer-Anpassung einer Kategorie, identifiziert über (Quelle, Art, Remote-ID). [kind] = `ContentKind.name`. */
@Serializable
data class BackupCategory(
    val sourceRef: Long,
    val kind: String,
    val remoteId: String,
    val customName: String? = null,
    val customSortOrder: Int? = null,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
)

/** Favorit bzw. ausgeblendeter Sender, identifiziert über (Quelle, Remote-ID). */
@Serializable
data class BackupChannel(
    val sourceRef: Long,
    val remoteId: String,
    val isFavorite: Boolean = false,
    val favoriteOrder: Int = 0,
    val isHidden: Boolean = false,
)

/** Favorit eines Profils (seit Favoriten pro Profil), Sender identifiziert über (Quelle, Remote-ID). */
@Serializable
data class BackupFavorite(
    val sourceRef: Long,
    val remoteId: String,
    val profileId: Long = Profile.DEFAULT_ID,
    val sortOrder: Int = 0,
)

/** Klartext-Inhalt der Backup-Datei (vor der Verschlüsselung). Enthält Geheimnisse - nie loggen. */
@Serializable
data class BackupPayload(
    val schema: Int = SCHEMA,
    val createdAt: Long = 0,
    val sources: List<BackupSource> = emptyList(),
    val categories: List<BackupCategory> = emptyList(),
    val channels: List<BackupChannel> = emptyList(),
    /** Favoriten pro Profil. Fehlt das Feld (altes Backup), gelten [BackupChannel.isFavorite]-Einträge als Favoriten von Profil 1. */
    val favorites: List<BackupFavorite> = emptyList(),
    val profiles: List<Profile> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
) {
    override fun toString(): String = "BackupPayload(***)"

    /** Effektive Favoriten: neues Feld, sonst Altformat (globale Favoriten gehören Profil 1). */
    fun effectiveFavorites(): List<BackupFavorite> =
        favorites.ifEmpty {
            channels.filter { it.isFavorite }.map { BackupFavorite(it.sourceRef, it.remoteId, Profile.DEFAULT_ID, it.favoriteOrder) }
        }

    companion object {
        const val SCHEMA = 1

        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
