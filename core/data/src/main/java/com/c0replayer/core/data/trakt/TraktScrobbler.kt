package com.c0replayer.core.data.trakt

import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.database.dao.VodDao
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.TraktTokens
import com.c0replayer.core.model.PlaybackAction
import com.c0replayer.core.model.PlaybackEvent
import com.c0replayer.core.model.PlaybackTracker
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.network.trakt.TraktAppCredentials
import com.c0replayer.core.network.trakt.TraktClient
import com.c0replayer.core.network.trakt.TraktMedia
import com.c0replayer.core.network.trakt.TraktScrobbleAction
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Sendet Start/Pause/Stop an Trakt (Scrobble-API), sobald der Benutzer verbunden ist und der Inhalt eine
 * IMDb- oder TMDb-ID besitzt. Trakt markiert Inhalte bei Stop ab 80 % automatisch als gesehen.
 * Abgelaufene Tokens werden per Refresh-Token erneuert. Fehler werden bewusst geschluckt.
 */
@Singleton
class TraktScrobbler @Inject constructor(
    private val secureStorage: SecureStorage,
    private val traktClient: TraktClient,
    private val vodDao: VodDao,
    private val clock: Clock,
) : PlaybackTracker {
    private val mutex = Mutex()
    private var lastSent: Pair<String, PlaybackAction>? = null

    override suspend fun onPlaybackEvent(event: PlaybackEvent) {
        if (event.type != ProgressType.MOVIE && event.type != ProgressType.EPISODE) return
        try {
            mutex.withLock {
                val key = "${event.type}:${event.itemId}"
                // Doppelte Ereignisse (z. B. Pause → Pause) nicht erneut senden.
                if (lastSent == key to event.action) return
                val client = secureStorage.traktClient() ?: return
                val token = validToken(client.first, client.second) ?: return
                val media = resolveMedia(event) ?: return
                val action = when (event.action) {
                    PlaybackAction.START -> TraktScrobbleAction.START
                    PlaybackAction.PAUSE -> TraktScrobbleAction.PAUSE
                    PlaybackAction.STOP -> TraktScrobbleAction.STOP
                }
                val result = traktClient.scrobble(client.first, token, action, media, event.progressPercent)
                if (result is AppResult.Success) lastSent = key to event.action
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Scrobbling ist optional und darf die Wiedergabe nie stören.
        }
    }

    internal suspend fun resolveMedia(event: PlaybackEvent): TraktMedia? = when (event.type) {
        ProgressType.MOVIE -> vodDao.getById(event.itemId)?.asModel()?.let(TraktMediaResolver::movie)
        ProgressType.EPISODE -> vodDao.getEpisode(event.itemId)?.asModel()?.let { episode ->
            TraktMediaResolver.episode(episode, vodDao.getById(episode.seriesId)?.asModel())
        }
        else -> null
    }

    private suspend fun validToken(clientId: String, clientSecret: String): String? {
        val tokens = secureStorage.traktTokens() ?: return null
        if (clock.nowMs() + REFRESH_SKEW_MS < tokens.expiresAtMs) return tokens.accessToken
        val refreshed = traktClient.refreshToken(TraktAppCredentials(clientId, clientSecret), tokens.refreshToken)
        return when (refreshed) {
            is AppResult.Success -> {
                val token = refreshed.data
                secureStorage.setTraktTokens(TraktTokens(token.accessToken, token.refreshToken, token.expiresAtMs))
                token.accessToken
            }
            is AppResult.Error -> null
        }
    }

    private companion object {
        const val REFRESH_SKEW_MS = 5 * 60_000L
    }
}
