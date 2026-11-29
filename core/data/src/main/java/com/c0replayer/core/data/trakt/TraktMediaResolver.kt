package com.c0replayer.core.data.trakt

import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.network.trakt.TraktIds
import com.c0replayer.core.network.trakt.TraktMedia

/** Reine Zuordnung lokaler Inhalte zu Trakt-Zielen – `null`, wenn weder IMDb- noch TMDb-ID vorliegt. */
object TraktMediaResolver {
    fun movie(item: VodItem): TraktMedia? = ids(item.imdbId, item.tmdbId)?.let { TraktMedia.Movie(it) }

    /** Bevorzugt die IDs der Episode selbst; sonst Serien-IDs + Staffel/Folge. */
    fun episode(episode: Episode, series: VodItem?): TraktMedia? {
        ids(episode.imdbId, episode.tmdbId)?.let { return TraktMedia.Episode(it) }
        if (series == null || episode.season <= 0 || episode.episode <= 0) return null
        return ids(series.imdbId, series.tmdbId)?.let { TraktMedia.ShowEpisode(it, episode.season, episode.episode) }
    }

    private fun ids(imdb: String?, tmdb: Long?): TraktIds? =
        if (imdb.isNullOrBlank() && tmdb == null) null else TraktIds(imdb = imdb?.takeIf { it.isNotBlank() }, tmdb = tmdb)
}
