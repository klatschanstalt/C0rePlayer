package com.c0replayer.core.model

/**
 * Brücke von Feature-Modulen zu quellenspezifischer Logik (implementiert in `:feature:settings`,
 * per Hilt gebunden). So müssen VOD/Player keine Netzwerk-Clients oder Zugangsdaten kennen.
 */
interface ContentResolver {
    /**
     * Lädt Staffeln/Episoden einer Serie bei Bedarf von der Quelle nach (Xtream, Plex, Jellyfin, Emby, Stremio)
     * und speichert sie in der Datenbank. @return `true` bei Erfolg (auch wenn bereits vorhanden).
     */
    suspend fun loadEpisodes(seriesId: Long): Boolean

    /**
     * Wandelt eine gespeicherte Stream-URL in eine direkt abspielbare URL um (z. B. Stremio-Stream-Endpunkte
     * oder ablaufende Tokens). Für M3U/Xtream wird die URL unverändert zurückgegeben.
     */
    suspend fun resolvePlayback(sourceId: Long, url: String): ResolvedStream?
}

data class ResolvedStream(
    val url: String,
    val userAgent: String? = null,
    val referrer: String? = null,
)
