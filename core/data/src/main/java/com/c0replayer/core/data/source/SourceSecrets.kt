package com.c0replayer.core.data.source

import com.c0replayer.core.database.repository.SourceRepository
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.SourceUrlSecrets
import com.c0replayer.core.model.SourceConfig
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Zentrale Stelle fuer geschuetzte Quellen-URLs (Audit CP-01). Schreiben: [add]/[update] legen sensible URLs
 * verschluesselt im [SecureStorage] ab und speichern in Room nur die Anzeige-URL. Lesen: [fullUrl]/[fullEpgUrl]/[full]
 * liefern die echte URL. Die vollstaendige URL darf nie geloggt, in Room gespeichert oder im Klartext exportiert werden.
 */
@Singleton
class SourceSecrets @Inject constructor(
    private val sources: SourceRepository,
    private val secureStorage: SecureStorage,
) {
    /** [source] mit echten URLs (Room-Wert, falls nichts Geheimes hinterlegt ist). */
    suspend fun full(source: SourceConfig): SourceConfig = secureStorage.fullSource(source)

    suspend fun fullUrl(source: SourceConfig): String = full(source).url

    suspend fun fullEpgUrl(source: SourceConfig): String? = full(source).epgUrl

    /** Quelle mit echten URLs per ID, `null` wenn unbekannt. */
    suspend fun get(id: Long): SourceConfig? = sources.get(id)?.let { full(it) }

    /** Legt [source] (mit echten URLs) an; Room erhaelt nur geschuetzte URLs. Liefert die neue ID. */
    suspend fun add(source: SourceConfig): Long {
        val (safe, secrets) = SourceUrlProtection.protect(source)
        val id = sources.add(safe)
        secureStorage.setSourceUrls(id, secrets?.toStored())
        return id
    }

    /** Aktualisiert [source] (mit echten URLs). */
    suspend fun update(source: SourceConfig) {
        val (safe, secrets) = SourceUrlProtection.protect(source)
        secureStorage.setSourceUrls(source.id, secrets?.toStored())
        sources.update(safe)
    }

    private fun SourceUrlProtection.SecretUrls.toStored() = SourceUrlSecrets(url = url, epgUrl = epgUrl)
}

/**
 * Einmaliger, idempotenter Start-Job (Audit CP-01): verschiebt Klartext-URLs mit Zugangsdaten aus Room
 * ins [SecureStorage] und ersetzt sie in Room durch Anzeige-URLs. Bereits bereinigte Quellen bleiben unberuehrt.
 */
@Singleton
class LegacySourceUrlMigrator @Inject constructor(
    private val sources: SourceRepository,
    private val secureStorage: SecureStorage,
) {
    /** Liefert die Anzahl der bereinigten Quellen. */
    suspend fun run(): Int {
        var migrated = 0
        for (source in sources.allOnce()) {
            val prot = SourceUrlProtection.protect(source.type, source.url, source.epgUrl)
            val secrets = prot.secrets ?: continue
            val existing = secureStorage.sourceUrls(source.id)
            // Zuerst sichern, dann Room bereinigen: bei Abbruch bleibt hoechstens der Klartext-Zustand erhalten.
            secureStorage.setSourceUrls(
                source.id,
                SourceUrlSecrets(url = secrets.url ?: existing?.url, epgUrl = secrets.epgUrl ?: existing?.epgUrl),
            )
            sources.update(source.copy(url = prot.displayUrl, epgUrl = prot.displayEpgUrl))
            migrated++
        }
        return migrated
    }
}
