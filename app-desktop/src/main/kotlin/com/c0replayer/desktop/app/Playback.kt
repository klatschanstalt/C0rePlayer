package com.c0replayer.desktop.app

import com.c0replayer.core.database.entity.WatchProgressEntity
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress
import com.c0replayer.desktop.ui.PlaybackRequest
import com.c0replayer.desktop.ui.ProgressTarget
import kotlinx.coroutines.flow.first

/**
 * Macht aus Sendern, Filmen und Episoden abspielbare [PlaybackRequest]s – dieselbe Auflösung wie die
 * Android-Wiedergabe (`ContentResolver.resolvePlayback`: Zugangsdaten, Stremio-Endpunkte, Plex/Jellyfin-Tokens).
 * Speichert außerdem den Fortschritt für „Fortsetzen“.
 */
class Playback(private val graph: AppGraph) {
    suspend fun forChannel(channel: Channel): PlaybackRequest? {
        val stream = graph.contentResolver.resolvePlayback(channel.sourceId, channel.streamUrl) ?: return null
        return PlaybackRequest(
            url = stream.url,
            title = channel.name,
            subtitle = channel.groupTitle,
            isLive = true,
            userAgent = stream.userAgent,
            referrer = stream.referrer,
        )
    }

    suspend fun forMovie(item: VodItem, resume: Boolean): PlaybackRequest? {
        val url = item.streamUrl?.takeIf { it.isNotBlank() } ?: return null
        val stream = graph.contentResolver.resolvePlayback(item.sourceId, url) ?: return null
        val key = WatchProgress.keyFor(ProgressType.MOVIE, item.id)
        return PlaybackRequest(
            url = stream.url,
            title = item.title,
            subtitle = listOfNotNull(item.year?.toString(), item.genre).joinToString(" · ").ifEmpty { null },
            isLive = false,
            userAgent = stream.userAgent,
            referrer = stream.referrer,
            startPositionMs = if (resume) resumePosition(key) else 0,
            progress = ProgressTarget(key, ProgressType.MOVIE, item.id, item.posterUrl, stream.persistentUrl ?: url),
        )
    }

    suspend fun forEpisode(series: VodItem, episode: Episode, resume: Boolean): PlaybackRequest? {
        val stream = graph.contentResolver.resolvePlayback(episode.sourceId, episode.streamUrl) ?: return null
        val key = WatchProgress.keyFor(ProgressType.EPISODE, episode.id)
        return PlaybackRequest(
            url = stream.url,
            title = series.title,
            subtitle = "S%02d E%02d · %s".format(episode.season, episode.episode, episode.title),
            isLive = false,
            userAgent = stream.userAgent,
            referrer = stream.referrer,
            startPositionMs = if (resume) resumePosition(key) else 0,
            progress = ProgressTarget(key, ProgressType.EPISODE, episode.id, series.posterUrl, stream.persistentUrl ?: episode.streamUrl),
        )
    }

    suspend fun resumePosition(key: String): Long {
        val profileId = graph.preferences.activeProfileId.first()
        val saved = graph.database.watchProgressDao().get(profileId, key) ?: return 0
        return if (saved.completed) 0 else saved.positionMs
    }

    suspend fun saveProgress(request: PlaybackRequest, positionMs: Long, durationMs: Long) {
        val target = request.progress ?: return
        if (durationMs <= 0) return
        val profileId = graph.preferences.activeProfileId.first()
        val completed = positionMs.toFloat() / durationMs >= WatchProgress.COMPLETION_THRESHOLD
        graph.database.watchProgressDao().upsert(
            WatchProgressEntity(
                contentKey = target.contentKey,
                type = target.type,
                itemId = target.itemId,
                title = request.title,
                posterUrl = target.posterUrl,
                streamUrl = target.persistentUrl,
                positionMs = positionMs,
                durationMs = durationMs,
                updatedAt = graph.clock.nowMs(),
                completed = completed,
                profileId = profileId,
            ),
        )
    }
}
