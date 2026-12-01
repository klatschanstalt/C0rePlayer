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

    /**
     * Setzt Zugangsdaten in eine credential-freie Platzhalter-URL (`c0re://source/...`) ein und liefert die
     * echte URL nur zur Laufzeit (Bilder, Download-Datenquelle). Normale URLs kommen unverändert zurück;
     * `null`, wenn die Zugangsdaten der Quelle fehlen.
     */
    suspend fun resolveUrl(url: String): String? = url
}

data class ResolvedStream(
    val url: String,
    val userAgent: String? = null,
    val referrer: String? = null,
    /** Credential-freie Form von [url] für Fortschritt/Download-Index; `null`, wenn [url] selbst gespeichert werden darf. */
    val persistentUrl: String? = null,
)
