package com.c0replayer.mobile.link

import android.content.Context
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.c0replayer.core.data.profile.ProfileRepository
import com.c0replayer.core.database.dao.WatchProgressDao
import com.c0replayer.core.database.repository.LiveRepository
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ProfileFilter
import com.c0replayer.core.model.WidgetUpdater
import com.c0replayer.mobile.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Hält dynamische Shortcuts (zuletzt gesehene Live-Kanäle des aktiven Profils, max. 3) und das Favoriten-Widget
 * aktuell. Läuft nur, solange die Activity sichtbar ist; das Widget wird zusätzlich datengetrieben über [WidgetUpdater]
 * (Datenschicht, Sync-Worker) aktualisiert und ist so nicht auf die UI angewiesen. Nur lokale Daten.
 */
@Singleton
class LauncherIntegration @Inject constructor(
    @ApplicationContext private val context: Context,
    private val liveRepository: LiveRepository,
    private val profileRepository: ProfileRepository,
    private val progressDao: WatchProgressDao,
    private val widgetUpdater: WidgetUpdater,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun start(scope: CoroutineScope) {
        scope.launch {
            profileRepository.activeProfile
                .flatMapLatest { profile ->
                    combine(
                        progressDao.observeContinueWatching(profile.id, CANDIDATE_WINDOW),
                        liveRepository.lockedCategoryIds(),
                    ) { progress, locked -> Triple(profile, progress, locked) }
                }
                .map { (profile, progress, locked) ->
                    val ids = ShortcutPlanner.recentChannelIds(
                        progress.map { RecentItem(it.type, it.itemId, it.updatedAt) },
                        CANDIDATE_LIMIT,
                    )
                    ids.mapNotNull { liveRepository.getChannel(it) }
                        .filter { DeepLinkPolicy.isChannelListable(it.categoryId, locked) }
                        .filterNot { ProfileFilter.isBlocked(it.categoryId, locked, profile) }
                        .take(ShortcutPlanner.MAX_DYNAMIC)
                }
                .distinctUntilChanged()
                .collect { publish(it) }
        }
        scope.launch {
            // Zusätzlich zu den Aufrufen der Datenschicht (Toggle, Sync-Worker): fängt u. a. Backup-Wiederherstellung ab.
            combine(liveRepository.favorites(), liveRepository.lockedCategoryIds(), profileRepository.activeProfile) { f, l, p -> Triple(f.map { it.id to it.name }, l, p.id) }
                .distinctUntilChanged()
                .collect { widgetUpdater.favoritesChanged() }
        }
    }

    private fun publish(channels: List<Channel>) {
        runCatching {
            val limit = ShortcutPlanner.dynamicLimit(ShortcutManagerCompat.getMaxShortcutCountPerActivity(context))
            val shortcuts = channels.take(limit).map { channel ->
                ShortcutInfoCompat.Builder(context, channelShortcutId(channel.id))
                    .setShortLabel(channel.name.take(LABEL_MAX))
                    .setLongLabel(channel.name.take(LONG_LABEL_MAX))
                    .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_livetv))
                    .setIntent(deepLinkIntent(context, DeepLinks.channelUri(channel.id)))
                    .setLongLived(true)
                    .build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        }
    }

    private companion object {
        const val CANDIDATE_WINDOW = 40
        const val CANDIDATE_LIMIT = 10
        const val LABEL_MAX = 24
        const val LONG_LABEL_MAX = 48
    }
}

/** ID des dynamischen Shortcuts eines Senders (auch für [ShortcutManagerCompat.reportShortcutUsed]). */
internal fun channelShortcutId(channelId: Long): String = "channel_$channelId"
