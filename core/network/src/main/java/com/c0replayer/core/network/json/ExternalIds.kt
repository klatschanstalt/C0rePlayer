package com.c0replayer.core.network.json

/** IMDb-/TMDb-IDs aus den unterschiedlichen Formaten der Quellen (für Trakt-Scrobbling). */
data class ExternalIds(val imdb: String? = null, val tmdb: Long? = null) {
    companion object {
        private val IMDB = Regex("""^tt\d{5,10}$""")

        fun imdbOrNull(raw: String?): String? = raw?.trim()?.takeIf { IMDB.matches(it) }

        fun tmdbOrNull(raw: String?): Long? = raw?.trim()?.toLongOrNull()?.takeIf { it > 0 }

        /** Plex-Guids: `imdb://tt0133093`, `tmdb://603`, `tvdb://…`. */
        fun fromPlexGuids(guids: List<String>): ExternalIds = ExternalIds(
            imdb = guids.firstNotNullOfOrNull { g -> g.takeIf { it.startsWith("imdb://") }?.removePrefix("imdb://")?.let(::imdbOrNull) },
            tmdb = guids.firstNotNullOfOrNull { g -> g.takeIf { it.startsWith("tmdb://") }?.removePrefix("tmdb://")?.let(::tmdbOrNull) },
        )

        /** Jellyfin/Emby `ProviderIds` (Schlüssel je nach Server `Imdb`/`IMDB`/`imdb`). */
        fun fromProviderIds(ids: Map<String, String>): ExternalIds = ExternalIds(
            imdb = ids.entries.firstOrNull { it.key.equals("imdb", true) }?.value?.let(::imdbOrNull),
            tmdb = ids.entries.firstOrNull { it.key.equals("tmdb", true) }?.value?.let(::tmdbOrNull),
        )

        /** Stremio-Meta-IDs: Cinemeta nutzt `tt…`, TMDb-Addons `tmdb:123`. */
        fun fromStremioId(id: String?): ExternalIds = when {
            id == null -> ExternalIds()
            id.startsWith("tmdb:") -> ExternalIds(tmdb = tmdbOrNull(id.removePrefix("tmdb:").substringBefore(':')))
            else -> ExternalIds(imdb = imdbOrNull(id.substringBefore(':')))
        }
    }
}
