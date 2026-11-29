package com.c0replayer.feature.vod

import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.WatchProgress
import java.util.Locale

/** Eine Staffel mit ihren nach Episodennummer sortierten Episoden. */
data class SeasonGroup(
    val season: Int,
    val episodes: List<Episode>,
)

/** Reine Logik für die Staffel-/Episoden-Matrix (JVM-testbar, ohne Android-Abhängigkeiten). */
object EpisodeMatrix {

    /** Staffel 0 enthält bei den meisten Quellen Specials und wird deshalb ans Ende sortiert. */
    const val SPECIALS_SEASON = 0

    private val seasonOrder = compareBy<Int> { if (it == SPECIALS_SEASON) Int.MAX_VALUE else it }

    fun progressKey(episode: Episode): String = WatchProgress.keyFor(ProgressType.EPISODE, episode.id)

    /** Gruppiert Episoden nach Staffel: reguläre Staffeln aufsteigend, Specials zuletzt. */
    fun group(episodes: List<Episode>): List<SeasonGroup> =
        episodes.groupBy { it.season }
            .toSortedMap(seasonOrder)
            .map { (season, list) -> SeasonGroup(season, list.sortedWith(compareBy({ it.episode }, { it.id }))) }

    /**
     * Bestimmt die Episode, die als Nächstes abgespielt werden soll:
     * - noch nichts gesehen → erste Episode,
     * - zuletzt geschaute Episode nicht beendet → diese Episode (Fortsetzen),
     * - zuletzt geschaute Episode beendet → die nächste nicht beendete Episode danach,
     * - alles gesehen → `null`.
     */
    fun nextUp(episodes: List<Episode>, progress: Map<String, WatchProgress>): Episode? {
        val ordered = group(episodes).flatMap { it.episodes }
        if (ordered.isEmpty()) return null
        val lastWatchedIndex = ordered.indices
            .filter { progress[progressKey(ordered[it])] != null }
            .maxByOrNull { progress.getValue(progressKey(ordered[it])).updatedAt }
            ?: return ordered.first()
        val lastWatched = ordered[lastWatchedIndex]
        if (progress.getValue(progressKey(lastWatched)).isCompleted.not()) return lastWatched
        return ordered.drop(lastWatchedIndex + 1).firstOrNull { progress[progressKey(it)]?.isCompleted != true }
    }

    /** Vorausgewählte Staffel: die der nächsten Episode, sonst die erste vorhandene. */
    fun defaultSeason(groups: List<SeasonGroup>, nextUp: Episode?): Int? =
        nextUp?.season?.takeIf { season -> groups.any { it.season == season } } ?: groups.firstOrNull()?.season

    /** 1, 2 → "S01E02". */
    fun code(season: Int, episode: Int): String = String.format(Locale.ROOT, "S%02dE%02d", season, episode)

    fun code(episode: Episode): String = code(episode.season, episode.episode)
}
