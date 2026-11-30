package com.c0replayer.core.data.backup

import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.data.sync.SourceSessions
import com.c0replayer.core.database.dao.BackupDao
import com.c0replayer.core.database.entity.FavoriteEntity
import com.c0replayer.core.database.entity.ProfileEntity
import com.c0replayer.core.database.entity.asEntity
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

/** Neu-Synchronisation einer Quelle nach dem Import (entkoppelt für Tests). */
interface SourceResync {
    /** `true` bei Erfolg. */
    suspend fun resync(sourceId: Long): Boolean
}

/** Zusammenfassung eines Backups bzw. eines abgeschlossenen Imports. */
data class BackupSummary(
    val sources: Int,
    val profiles: Int,
    val categories: Int,
    val favorites: Int,
    /** Nur nach dem Import: Quellen, deren Neu-Sync fehlschlug (Kategorie-/Favoriten-Anpassungen dann ggf. nicht angewendet). */
    val failedSyncs: Int = 0,
)

/**
 * Verschlüsseltes Backup (siehe [BackupCrypto]): Quellen inkl. Zugangsdaten, Favoriten/ausgeblendete Sender,
 * Kategorie-Anpassungen, Profile und Präferenzen (inkl. Player-Einstellungen). Inhalte (Sender, VOD, EPG) sind
 * nicht enthalten; sie werden nach dem Import durch einen Sync neu geladen, danach greifen die Anpassungen.
 * Nicht enthalten: Kindersicherungs-PIN, OpenSubtitles-/Trakt-Zugänge, Wiedergabefortschritt.
 */
@Singleton
class BackupManager @Inject constructor(
    private val dao: BackupDao,
    private val secureStorage: SecureStorage,
    private val preferences: UserPreferencesRepository,
    private val resync: SourceResync,
    private val clock: Clock,
) {
    /** Erzeugt die verschlüsselte Backup-Datei. */
    suspend fun export(password: CharArray): ByteArray = withContext(Dispatchers.Default) {
        val sources = dao.allSources()
        val payload = BackupPayload(
            createdAt = clock.nowMs(),
            sources = sources.map { BackupSource(it.id, it.asModel(), secureStorage.credentials(it.id)) },
            categories = dao.customizedCategories().map {
                BackupCategory(it.sourceId, it.kind.name, it.remoteId, it.customName, it.customSortOrder, it.isHidden, it.isLocked)
            },
            channels = dao.flaggedChannels().map {
                BackupChannel(it.sourceId, it.remoteId, isFavorite = false, favoriteOrder = 0, isHidden = it.isHidden)
            },
            favorites = dao.allFavorites().map { BackupFavorite(it.sourceId, it.remoteId, it.profileId, it.sortOrder) },
            profiles = dao.allProfiles().map { it.asModel() },
            preferences = preferences.preferences.first(),
        )
        BackupCrypto.encrypt(BackupPayload.json.encodeToString(BackupPayload.serializer(), payload).encodeToByteArray(), password)
    }

    /** Entschlüsselt und parst, ohne etwas zu ändern (für die Bestätigung vor dem Ersetzen). */
    suspend fun decode(file: ByteArray, password: CharArray): BackupPayload = withContext(Dispatchers.Default) {
        val plain = BackupCrypto.decrypt(file, password)
        val payload = try {
            BackupPayload.json.decodeFromString(BackupPayload.serializer(), plain.decodeToString())
        } catch (e: SerializationException) {
            throw BackupException.InvalidFormat("Unreadable backup content", e)
        } catch (e: IllegalArgumentException) {
            throw BackupException.InvalidFormat("Unreadable backup content", e)
        }
        if (payload.schema > BackupPayload.SCHEMA) throw BackupException.UnsupportedVersion(payload.schema)
        payload
    }

    fun summarize(payload: BackupPayload) = BackupSummary(
        sources = payload.sources.size,
        profiles = payload.profiles.size,
        categories = payload.categories.size,
        favorites = payload.effectiveFavorites().size,
    )

    /** Ersetzt Quellen, Profile und Präferenzen durch den Inhalt von [payload] (nach Bestätigung durch den Nutzer). */
    suspend fun restore(payload: BackupPayload, resyncSources: Boolean = true): BackupSummary {
        val profiles = normalizedProfiles(payload.profiles)
        val oldIds = dao.allSources().map { it.id }

        val newIds = dao.replaceAll(
            sources = payload.sources.map { it.config.copy(lastSyncedAt = null).asEntity() },
            profiles = profiles.map { ProfileEntity(it.id, it.name, it.isKids) },
        )
        oldIds.forEach { secureStorage.setCredentials(it, null) }
        val refToNew = payload.sources.map { it.ref }.zip(newIds).toMap()

        payload.sources.zip(newIds).forEach { (source, newId) ->
            secureStorage.setCredentials(newId, source.credentials?.forNewSource(source, newId))
        }

        val active = payload.preferences.activeProfileId.takeIf { id -> profiles.any { it.id == id } } ?: Profile.DEFAULT_ID
        preferences.update { payload.preferences.copy(activeProfileId = active) }

        var failed = 0
        for ((ref, newId) in refToNew) {
            if (resyncSources && !resync.resync(newId)) failed++
            applyFlags(payload, ref, newId)
        }
        return summarize(payload).copy(profiles = profiles.size, failedSyncs = failed)
    }

    private suspend fun applyFlags(payload: BackupPayload, ref: Long, newId: Long) {
        payload.categories.filter { it.sourceRef == ref }.forEach { c ->
            val kind = ContentKind.entries.firstOrNull { it.name == c.kind } ?: return@forEach
            dao.applyCategoryFlags(newId, kind, c.remoteId, c.customName, c.customSortOrder, c.isHidden, c.isLocked)
        }
        payload.channels.filter { it.sourceRef == ref }.forEach { c ->
            dao.applyChannelFlags(newId, c.remoteId, c.isHidden)
        }
        payload.effectiveFavorites().filter { it.sourceRef == ref }.forEach { f ->
            if (dao.profileCount(f.profileId) == 0) return@forEach
            val channelId = dao.channelId(newId, f.remoteId) ?: return@forEach
            dao.insertFavorite(FavoriteEntity(f.profileId, channelId, f.sortOrder))
        }
    }

    /** Standardprofil (id 1) ist immer vorhanden; Duplikate nach ID werden verworfen. */
    private fun normalizedProfiles(list: List<Profile>): List<Profile> {
        val unique = list.distinctBy { it.id }.filter { it.id > 0 }
        return if (unique.any { it.isDefault }) unique else listOf(Profile(Profile.DEFAULT_ID, Profile.DEFAULT_NAME)) + unique
    }

    /**
     * Sitzungs-Token sind an die alte Quell-ID bzw. Geräte-ID gebunden: Plex bekommt die neue Geräte-ID,
     * Jellyfin/Emby melden sich mit dem gesicherten Passwort neu an.
     */
    private fun SourceCredentials.forNewSource(source: BackupSource, newId: Long): SourceCredentials = when (source.config.type) {
        SourceType.PLEX -> copy(userId = SourceSessions.deviceId(source.config.copy(id = newId)))
        SourceType.JELLYFIN, SourceType.EMBY -> SourceCredentials(password = password)
        else -> this
    }
}
