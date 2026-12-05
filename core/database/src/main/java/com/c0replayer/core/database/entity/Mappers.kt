package com.c0replayer.core.database.entity

import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.model.Profile
import com.c0replayer.core.model.Episode
import com.c0replayer.core.model.OfflineDownload
import com.c0replayer.core.model.Reminder
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.VodItem
import com.c0replayer.core.model.WatchProgress

fun SourceEntity.asModel() = SourceConfig(id, name, type, url, username, epgUrl, userAgent, epgOffsetMinutes, enabled, sortOrder, lastSyncedAt, createdAt)
fun SourceConfig.asEntity() = SourceEntity(id, name, type, url, username, epgUrl, userAgent, epgOffsetMinutes, enabled, sortOrder, lastSyncedAt, createdAt)

fun CategoryEntity.asModel() = Category(id, sourceId, remoteId, name, customName, kind, customSortOrder ?: remoteOrder, isHidden, isLocked)
fun Category.asImport(syncToken: Long) = CategoryImport(id, sourceId, remoteId, name, kind, sortOrder, syncToken)

fun ChannelEntity.asModel() = Channel(
    id = id, sourceId = sourceId, categoryId = categoryId, remoteId = remoteId, name = name, number = number,
    logoUrl = logoUrl, streamUrl = streamUrl, epgChannelId = epgChannelId, groupTitle = groupTitle,
    catchupType = catchupType, catchupDays = catchupDays, catchupSource = catchupSource,
    isFavorite = isFavorite, isHidden = isHidden, sortOrder = sortOrder, userAgent = userAgent, referrer = referrer,
)

fun Channel.asImport(syncToken: Long) = ChannelImport(
    id = id, sourceId = sourceId, categoryId = categoryId, remoteId = remoteId, name = name, number = number,
    logoUrl = logoUrl, streamUrl = streamUrl, epgChannelId = epgChannelId, groupTitle = groupTitle,
    catchupType = catchupType, catchupDays = catchupDays, catchupSource = catchupSource,
    sortOrder = sortOrder, syncToken = syncToken, userAgent = userAgent, referrer = referrer,
)

fun EpgProgramEntity.asModel() = EpgProgram(id, sourceId, epgChannelId, startMs, endMs, title, subtitle, description, category, iconUrl, episodeNum, isSportEvent, isLive)
fun EpgProgram.asEntity(id: Long, syncToken: Long) = EpgProgramEntity(id, sourceId, epgChannelId, startMs, endMs, title, subtitle, description, category, iconUrl, episodeNum, isSportEvent, isLive, syncToken)

fun VodItemEntity.asModel() = VodItem(id, sourceId, categoryId, remoteId, kind, title, plot, posterUrl, backdropUrl, year, rating, genre, durationSec, streamUrl, containerExtension, addedAt, imdbId, tmdbId, userAgent, referrer)
fun VodItem.asEntity(syncToken: Long) = VodItemEntity(id, sourceId, categoryId, remoteId, kind, title, plot, posterUrl, backdropUrl, year, rating, genre, durationSec, streamUrl, containerExtension, addedAt, syncToken, imdbId, tmdbId, userAgent, referrer)

fun EpisodeEntity.asModel() = Episode(id, seriesId, sourceId, remoteId, season, episode, title, plot, streamUrl, durationSec, thumbnailUrl, imdbId, tmdbId)
fun Episode.asEntity() = EpisodeEntity(id, seriesId, sourceId, remoteId, season, episode, title, plot, streamUrl, durationSec, thumbnailUrl, imdbId, tmdbId)

fun WatchProgressEntity.asModel() = WatchProgress(contentKey, type, itemId, title, posterUrl, streamUrl, positionMs, durationMs, updatedAt)
fun ProfileEntity.asModel() = Profile(id, name, isKids)
fun Profile.asEntity() = ProfileEntity(id, name, isKids)

fun WatchProgress.asEntity(profileId: Long = 1) =
    WatchProgressEntity(contentKey, type, itemId, title, posterUrl, streamUrl, positionMs, durationMs, updatedAt, isCompleted, profileId)

fun ReminderEntity.asModel() = Reminder(id, programId, channelId, title, channelName, startMs)
fun Reminder.asEntity() = ReminderEntity(id, programId, channelId, title, channelName, startMs)

fun DownloadEntity.asModel() = OfflineDownload(id, contentKey, title, posterUrl, uri, state, bytesDownloaded, totalBytes, createdAt)
fun OfflineDownload.asEntity() = DownloadEntity(id, contentKey, title, posterUrl, uri, state, bytesDownloaded, totalBytes, createdAt)
