package com.c0replayer.core.data.backup

import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.data.source.SourceUrlProtection
import com.c0replayer.core.data.sync.SourceSessions
import com.c0replayer.core.database.dao.BackupDao
import com.c0replayer.core.database.entity.FavoriteEntity
import com.c0replayer.core.database.entity.WatchProgressEntity
import com.c0replayer.core.database.entity.ProfileEntity
import com.c0replayer.core.database.entity.asEntity
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.SourceUrlSecrets
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

/** Neu-Synchronisation einer Quelle nach dem Import (entkoppelt für Tests). */
interface SourceResync {
    /** `true` bei Erfolg. */
    suspend fun resync(sourceId: Long): Boolean

    /**
     * Laedt die Episoden der Serie (lokale Room-ID) nach, damit Episoden-Fortschritt zugeordnet werden kann
     * (Episoden entstehen nicht im Sync, sondern erst beim Oeffnen einer Serie). Standard: nichts tun.
     */
    suspend fun loadEpisodes(seriesId: Long): Boolean = false
}

/** Lokaler, verschluesselter Snapshot des Ausgangsbestands waehrend eines Restores (App-Speicher). */
interface RestoreSnapshotStore {
    suspend fun save(bytes: ByteArray)

    /** `null`, wenn kein (lesbarer) Snapshot vorliegt. */
    suspend fun load(): ByteArray?

    suspend fun clear()
}

/** Ergebnis eines Restore-Versuchs; ersetzt pauschales runCatching in der UI. */
sealed interface RestoreOutcome {
    data class Success(val summary: BackupSummary) : RestoreOutcome

    /** Lokale Aktivierung fehlgeschlagen; Ausgangsbestand wurde wiederhergestellt ([rolledBack]) bzw. nicht. */
    data class Failed(val rolledBack: Boolean, val cause: Throwable) : RestoreOutcome
}

/** Zusammenfassung eines Backups bzw. eines abgeschlossenen Imports. */
data class BackupSummary(
    val sources: Int,
    val profiles: Int,
    val categories: Int,
    val favorites: Int,
    /** Nur nach dem Import: Quellen, deren Neu-Sync fehlschlug (Kategorie-/Favoriten-Anpassungen dann ggf. nicht angewendet). */
    val failedSyncs: Int = 0,
    /** Anzahl gesicherter Fortschrittseintraege (Filme/Episoden/Sender). */
    val progress: Int = 0,
    val hasParentalPin: Boolean = false,
    val hasOpenSubtitles: Boolean = false,
    val hasTrakt: Boolean = false,
)

/**
 * Verschlüsseltes Backup (siehe [BackupCrypto]): Quellen inkl. Zugangsdaten, Favoriten/ausgeblendete Sender,
 * Kategorie-Anpassungen, Profile und Präferenzen (inkl. Player-Einstellungen), Kindersicherungs-PIN (nur der
 * PBKDF2-Hash), OpenSubtitles-/Trakt-Zugänge und Wiedergabefortschritt (Filme, Episoden, Sender; portabel über
 * Quelle + Remote-ID). Inhalte (Sender, VOD, EPG) sind nicht enthalten; sie werden nach dem Import durch einen
 * Sync neu geladen, danach greifen Anpassungen und Fortschritt. Nicht enthalten: Catch-up-Fortschritt (an
 * flüchtige EPG-IDs gebunden), Downloads, Erinnerungen. Ein Restore ersetzt den lokalen Fortschritt vollständig
 * (bei Backups ohne Fortschritt bleibt er leer, da die alten IDs nach dem Ersetzen der Quellen ungültig sind).
 * Geheimnisse (PIN-Hash, Zugänge) liegen nur im passwortverschlüsselten Payload und werden nie geloggt; bei
 * Backups älterer App-Versionen (`secretsIncluded = false`) bleiben lokale Werte unverändert.
 */
@Singleton
class BackupManager @Inject constructor(
    private val dao: BackupDao,
    private val secureStorage: SecureStorage,
    private val preferences: UserPreferencesRepository,
    private val resync: SourceResync,
    private val snapshots: RestoreSnapshotStore,
    private val clock: Clock,
) {
    /** Erzeugt die verschlüsselte Backup-Datei. */
    suspend fun export(password: CharArray): ByteArray = withContext(Dispatchers.Default) {
        val payload = buildPayload()
        BackupCrypto.encrypt(BackupPayload.json.encodeToString(BackupPayload.serializer(), payload).encodeToByteArray(), password)
    }

    private suspend fun buildPayload(): BackupPayload {
        val sources = dao.allSources()
        return BackupPayload(
            createdAt = clock.nowMs(),
            // Voll-URLs nur im (passwortverschluesselten) Payload; Room haelt bereinigte Anzeige-URLs (Audit CP-01).
            sources = sources.map { BackupSource(it.id, secureStorage.fullSource(it.asModel()), secureStorage.credentials(it.id)) },
            categories = dao.customizedCategories().map {
                BackupCategory(it.sourceId, it.kind.name, it.remoteId, it.customName, it.customSortOrder, it.isHidden, it.isLocked)
            },
            channels = dao.flaggedChannels().map {
                BackupChannel(it.sourceId, it.remoteId, isFavorite = false, favoriteOrder = 0, isHidden = it.isHidden)
            },
            favorites = dao.allFavorites().map { BackupFavorite(it.sourceId, it.remoteId, it.profileId, it.sortOrder) },
            profiles = dao.allProfiles().map { it.asModel() },
            preferences = preferences.preferences.first().copy(restoreInProgress = false),
            secretsIncluded = true,
            parentalPin = secureStorage.parentalPinHash(),
            openSubtitles = secureStorage.openSubtitlesConfig().let { (key, user, pass) ->
                if (key == null && user == null && pass == null) null else BackupOpenSubtitles(key, user, pass)
            },
            trakt = secureStorage.traktClient()?.let { (id, secret) ->
                BackupTrakt(id, secret.takeIf(String::isNotEmpty), secureStorage.traktTokens())
            },
            watchProgress = exportProgress(),
        )
    }

    /** Fortschritt mit portablem Schluessel; nicht aufloesbare Elemente und Catch-up entfallen. */
    private suspend fun exportProgress(): List<BackupWatchProgress> = dao.allProgress().mapNotNull { p ->
        val ref = when (p.type) {
            ProgressType.MOVIE -> dao.vodRef(p.itemId)
            ProgressType.EPISODE -> dao.episodeRef(p.itemId)
            ProgressType.LIVE -> dao.channelRef(p.itemId)
            ProgressType.CATCHUP -> null
        } ?: return@mapNotNull null
        BackupWatchProgress(
            sourceRef = ref.sourceId, type = p.type.name, remoteId = ref.remoteId, seriesRemoteId = ref.seriesRemoteId,
            title = p.title, posterUrl = p.posterUrl, streamUrl = p.streamUrl, positionMs = p.positionMs,
            durationMs = p.durationMs, updatedAt = p.updatedAt, completed = p.completed, profileId = p.profileId,
        )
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
        progress = payload.watchProgress.size,
        hasParentalPin = payload.parentalPin != null,
        hasOpenSubtitles = payload.openSubtitles != null,
        hasTrakt = payload.trakt != null,
    )

    /** Nur fuer Tests: wird nach dem Room-Schritt aufgerufen (Fehler-/Abbruch-Simulation). */
    internal var afterRoomStep: suspend () -> Unit = {}

    /** Nur fuer Tests: false simuliert einen Prozessabbruch (kein Rollback im selben Lauf). */
    internal var rollbackOnFailure: Boolean = true

    /**
     * Ersetzt Quellen, Profile und Präferenzen durch [payload]. Ablauf: Snapshot des Ausgangsbestands (verschluesselt,
     * App-Speicher) -> Marker `restoreInProgress` -> Room (eine Transaktion) -> Zugangsdaten -> Praeferenzen ->
     * Marker loeschen. Bei Fehler/Abbruch Rollback aus dem Snapshot; erst danach (nach erfolgreicher lokaler
     * Aktivierung) folgt der externe Sync.
     * @throws RestoreFailedException wenn die lokale Aktivierung fehlschlug (Details in [RestoreFailedException.rolledBack]).
     */
    suspend fun restore(payload: BackupPayload, resyncSources: Boolean = true): BackupSummary {
        val snapshotBytes = BackupPayload.json
            .encodeToString(BackupPayload.serializer(), buildPayload()).encodeToByteArray()
        snapshots.save(snapshotBytes)
        preferences.update { it.copy(restoreInProgress = true) }

        val profiles = normalizedProfiles(payload.profiles)
        val refToNew: Map<Long, Long>
        try {
            refToNew = applyLocal(payload, profiles, restoring = true)
        } catch (e: Throwable) {
            if (!rollbackOnFailure) throw e
            val rolledBack = withContext(NonCancellable) { rollback(snapshotBytes, resyncSources) }
            if (e is CancellationException) throw e
            throw RestoreFailedException(rolledBack, e)
        }
        // Lokale Aktivierung abgeschlossen: Marker und Snapshot entfernen (auch bei Abbruch).
        withContext(NonCancellable) {
            preferences.update { it.copy(restoreInProgress = false) }
            snapshots.clear()
        }

        var failed = 0
        for ((ref, newId) in refToNew) {
            if (resyncSources && !resync.resync(newId)) failed++
            applyFlags(payload, ref, newId)
            applyProgress(payload, ref, newId, resyncSources)
        }
        return summarize(payload).copy(profiles = profiles.size, failedSyncs = failed)
    }

    /** Wie [restore], aber als Ergebnisobjekt (kein pauschales runCatching in der UI). */
    suspend fun restoreCatching(payload: BackupPayload, resyncSources: Boolean = true): RestoreOutcome = try {
        RestoreOutcome.Success(restore(payload, resyncSources))
    } catch (e: RestoreFailedException) {
        RestoreOutcome.Failed(e.rolledBack, e.cause ?: e)
    }

    /**
     * Start-Recovery: ist [UserPreferences.restoreInProgress] gesetzt, wird der Ausgangsbestand aus dem Snapshot
     * wiederhergestellt (fehlt er, wird nur der Marker geloescht). Liefert `true`, wenn ein Rollback stattfand.
     */
    suspend fun recoverIfInterrupted(resyncSources: Boolean = true): Boolean {
        if (!preferences.preferences.first().restoreInProgress) return false
        val bytes = snapshots.load()
        val rolledBack = bytes != null && withContext(NonCancellable) { rollback(bytes, resyncSources) }
        withContext(NonCancellable) {
            preferences.update { it.copy(restoreInProgress = false) }
            snapshots.clear()
        }
        return rolledBack
    }

    /** Room (Transaktion) -> Credentials -> Praeferenzen. Gibt Backup-Ref -> neue Quell-ID zurueck. */
    private suspend fun applyLocal(payload: BackupPayload, profiles: List<Profile>, restoring: Boolean): Map<Long, Long> {
        val oldIds = dao.allSources().map { it.id }
        // Auch alte Backups mit Klartext-URLs: Room bekommt nur bereinigte URLs, Voll-URLs gehen ins SecureStorage.
        val protectedSources = payload.sources.map { SourceUrlProtection.protect(it.config.copy(lastSyncedAt = null)) }
        val newIds = dao.replaceAll(
            sources = protectedSources.map { (config, _) -> config.asEntity() },
            profiles = profiles.map { ProfileEntity(it.id, it.name, it.isKids) },
        )
        if (restoring) afterRoomStep()
        oldIds.forEach { secureStorage.setCredentials(it, null) }
        val refToNew = payload.sources.map { it.ref }.zip(newIds).toMap()
        payload.sources.zip(newIds).forEach { (source, newId) ->
            secureStorage.setCredentials(newId, if (restoring) source.credentials?.forNewSource(source, newId) else source.credentials)
        }
        protectedSources.zip(newIds).forEach { (prot, newId) ->
            prot.second?.let { secureStorage.setSourceUrls(newId, SourceUrlSecrets(it.url, it.epgUrl)) }
        }
        if (payload.secretsIncluded) applySecrets(payload)
        val active = payload.preferences.activeProfileId.takeIf { id -> profiles.any { it.id == id } } ?: Profile.DEFAULT_ID
        // Der Marker bleibt waehrend der Aktivierung gesetzt; ein Rollback setzt ihn selbst zurueck.
        preferences.update { payload.preferences.copy(activeProfileId = active, restoreInProgress = restoring) }
        return refToNew
    }

    /** Setzt PIN-Hash und Zugaenge exakt auf den Payload-Stand (fehlend = nicht eingerichtet). Nie loggen. */
    private suspend fun applySecrets(payload: BackupPayload) {
        secureStorage.setParentalPinHash(payload.parentalPin)
        val os = payload.openSubtitles
        secureStorage.setOpenSubtitles(os?.apiKey, os?.username, os?.password)
        val trakt = payload.trakt
        secureStorage.setTraktClient(trakt?.clientId, trakt?.clientSecret)
        secureStorage.setTraktTokens(if (trakt?.clientId.isNullOrBlank()) null else trakt?.tokens)
    }

    /** Stellt den Ausgangsbestand wieder her; Inhalte (Sender/EPG) kommen durch den naechsten Sync zurueck. */
    private suspend fun rollback(snapshotBytes: ByteArray, resyncSources: Boolean): Boolean = try {
        val snap = BackupPayload.json.decodeFromString(BackupPayload.serializer(), snapshotBytes.decodeToString())
        val refToNew = applyLocal(snap, normalizedProfiles(snap.profiles), restoring = false)
        preferences.update { it.copy(restoreInProgress = false, activeSourceId = refToNew[it.activeSourceId] ?: 0L) }
        snapshots.clear()
        for ((ref, newId) in refToNew) {
            if (resyncSources) resync.resync(newId)
            applyFlags(snap, ref, newId)
            applyProgress(snap, ref, newId, resyncSources)
        }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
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

    /**
     * Ordnet Fortschritt nach dem Sync den neuen Room-IDs zu (Quelle + Remote-ID). Best effort: nicht aufloesbare
     * Elemente und Fehler einzelner Eintraege fuehren nicht zum Abbruch. Episoden werden bei Bedarf einmal je Serie
     * nachgeladen ([SourceResync.loadEpisodes]; nur wenn [loadEpisodes]).
     */
    private suspend fun applyProgress(payload: BackupPayload, ref: Long, newId: Long, loadEpisodes: Boolean) {
        val loadedSeries = HashSet<String>()
        for (p in payload.watchProgress) {
            if (p.sourceRef != ref) continue
            try {
                val type = p.progressType ?: continue
                if (type == ProgressType.CATCHUP || dao.profileCount(p.profileId) == 0) continue
                val itemId = when (type) {
                    ProgressType.MOVIE -> dao.vodId(newId, ContentKind.MOVIE, p.remoteId)
                    ProgressType.LIVE -> dao.channelId(newId, p.remoteId)
                    ProgressType.EPISODE -> {
                        val series = p.seriesRemoteId ?: continue
                        dao.episodeId(newId, p.remoteId, series) ?: if (loadEpisodes && loadedSeries.add(series)) {
                            dao.vodId(newId, ContentKind.SERIES, series)?.let { resync.loadEpisodes(it) }
                            dao.episodeId(newId, p.remoteId, series)
                        } else {
                            null
                        }
                    }
                    ProgressType.CATCHUP -> null
                } ?: continue
                val old = "c0re://source/$ref/"
                dao.insertProgress(
                    WatchProgressEntity(
                        contentKey = WatchProgress.keyFor(type, itemId), type = type, itemId = itemId, title = p.title,
                        posterUrl = p.posterUrl,
                        // Credential-freie Platzhalter tragen die Quell-ID: auf die neue ID umschreiben.
                        streamUrl = if (p.streamUrl.startsWith(old)) "c0re://source/$newId/" + p.streamUrl.removePrefix(old) else p.streamUrl,
                        positionMs = p.positionMs, durationMs = p.durationMs, updatedAt = p.updatedAt,
                        completed = p.completed, profileId = p.profileId,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Einzelner Eintrag nicht anwendbar: auslassen.
            }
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

/** Lokale Aktivierung eines Backups fehlgeschlagen; [rolledBack] = Ausgangsbestand wurde wiederhergestellt. */
class RestoreFailedException(val rolledBack: Boolean, cause: Throwable) : Exception("Backup restore failed", cause)
