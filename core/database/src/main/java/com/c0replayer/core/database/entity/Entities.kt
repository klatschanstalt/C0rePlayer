package com.c0replayer.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.DownloadState
import com.c0replayer.core.model.ProgressType
import com.c0replayer.core.model.SourceType

@Entity(tableName = "sources")
data class SourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: SourceType,
    val url: String,
    val username: String?,
    val epgUrl: String?,
    val userAgent: String?,
    val epgOffsetMinutes: Int,
    val enabled: Boolean,
    val sortOrder: Int,
    val lastSyncedAt: Long?,
    val createdAt: Long,
)

@Entity(
    tableName = "categories",
    foreignKeys = [ForeignKey(SourceEntity::class, ["id"], ["sourceId"], onDelete = ForeignKey.CASCADE)],
    indices = [
        Index(value = ["sourceId", "syncToken"]),
        Index(value = ["kind", "isHidden", "remoteOrder"]),
    ],
)
data class CategoryEntity(
    @PrimaryKey val id: Long,
    val sourceId: Long,
    val remoteId: String,
    val name: String,
    val kind: ContentKind,
    val remoteOrder: Int,
    val syncToken: Long,
    // Benutzer-Anpassungen: werden beim Re-Import NICHT überschrieben (siehe CategoryImport).
    @ColumnInfo(defaultValue = "NULL") val customName: String? = null,
    @ColumnInfo(defaultValue = "NULL") val customSortOrder: Int? = null,
    @ColumnInfo(defaultValue = "0") val isHidden: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isLocked: Boolean = false,
)

/** Partielles Entity für Importe: aktualisiert nur Quelldaten, Benutzer-Flags bleiben erhalten. */
data class CategoryImport(
    val id: Long,
    val sourceId: Long,
    val remoteId: String,
    val name: String,
    val kind: ContentKind,
    val remoteOrder: Int,
    val syncToken: Long,
)

@Entity(
    tableName = "channels",
    foreignKeys = [ForeignKey(SourceEntity::class, ["id"], ["sourceId"], onDelete = ForeignKey.CASCADE)],
    indices = [
        Index(value = ["sourceId", "syncToken"]),
        Index(value = ["categoryId", "sortOrder"]),
        Index(value = ["epgChannelId"]),
        Index(value = ["isFavorite", "favoriteOrder"]),
    ],
)
data class ChannelEntity(
    @PrimaryKey val id: Long,
    val sourceId: Long,
    val categoryId: Long?,
    val remoteId: String,
    val name: String,
    val number: Int?,
    val logoUrl: String?,
    val streamUrl: String,
    val epgChannelId: String?,
    val groupTitle: String?,
    val catchupType: CatchupType,
    val catchupDays: Int,
    val catchupSource: String?,
    val sortOrder: Int,
    val syncToken: Long,
    // Benutzer-Flags: überleben einen Re-Import der Playlist (siehe ChannelImport).
    @ColumnInfo(defaultValue = "0") val isFavorite: Boolean = false,
    @ColumnInfo(defaultValue = "0") val favoriteOrder: Int = 0,
    @ColumnInfo(defaultValue = "0") val isHidden: Boolean = false,
    @ColumnInfo(defaultValue = "NULL") val userAgent: String? = null,
    @ColumnInfo(defaultValue = "NULL") val referrer: String? = null,
)

/** Partielles Entity für Importe: aktualisiert nur Quelldaten, Favoriten/Ausblendungen bleiben erhalten. */
data class ChannelImport(
    val id: Long,
    val sourceId: Long,
    val categoryId: Long?,
    val remoteId: String,
    val name: String,
    val number: Int?,
    val logoUrl: String?,
    val streamUrl: String,
    val epgChannelId: String?,
    val groupTitle: String?,
    val catchupType: CatchupType,
    val catchupDays: Int,
    val catchupSource: String?,
    val sortOrder: Int,
    val syncToken: Long,
    val userAgent: String? = null,
    val referrer: String? = null,
)

/** Pro-Eintrag-Header eines Streams (Abfrageergebnis für die Wiedergabe-Auflösung). */
data class StreamHeaders(val userAgent: String?, val referrer: String?)

@Entity(
    tableName = "epg_programs",
    indices = [
        Index(value = ["epgChannelId", "startMs"]),
        Index(value = ["startMs", "endMs"]),
        Index(value = ["isSportEvent", "startMs"]),
        Index(value = ["sourceId", "syncToken"]),
    ],
)
data class EpgProgramEntity(
    @PrimaryKey val id: Long,
    val sourceId: Long,
    val epgChannelId: String,
    val startMs: Long,
    val endMs: Long,
    val title: String,
    val subtitle: String?,
    val description: String?,
    val category: String?,
    val iconUrl: String?,
    val episodeNum: String?,
    val isSportEvent: Boolean,
    val isLive: Boolean,
    val syncToken: Long,
)

@Entity(
    tableName = "vod_items",
    foreignKeys = [ForeignKey(SourceEntity::class, ["id"], ["sourceId"], onDelete = ForeignKey.CASCADE)],
    indices = [
        Index(value = ["sourceId", "syncToken"]),
        Index(value = ["kind", "addedAt"]),
        Index(value = ["categoryId", "title"]),
    ],
)
data class VodItemEntity(
    @PrimaryKey val id: Long,
    val sourceId: Long,
    val categoryId: Long?,
    val remoteId: String,
    val kind: ContentKind,
    val title: String,
    val plot: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val year: Int?,
    val rating: Double?,
    val genre: String?,
    val durationSec: Long?,
    val streamUrl: String?,
    val containerExtension: String?,
    val addedAt: Long,
    val syncToken: Long,
    @ColumnInfo(defaultValue = "NULL") val imdbId: String? = null,
    @ColumnInfo(defaultValue = "NULL") val tmdbId: Long? = null,
    @ColumnInfo(defaultValue = "NULL") val userAgent: String? = null,
    @ColumnInfo(defaultValue = "NULL") val referrer: String? = null,
)

@Entity(
    tableName = "episodes",
    foreignKeys = [ForeignKey(VodItemEntity::class, ["id"], ["seriesId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["seriesId", "season", "episode"])],
)
data class EpisodeEntity(
    @PrimaryKey val id: Long,
    val seriesId: Long,
    val sourceId: Long,
    val remoteId: String,
    val season: Int,
    val episode: Int,
    val title: String,
    val plot: String?,
    val streamUrl: String,
    val durationSec: Long?,
    val thumbnailUrl: String?,
    @ColumnInfo(defaultValue = "NULL") val imdbId: String? = null,
    @ColumnInfo(defaultValue = "NULL") val tmdbId: Long? = null,
)

@Entity(
    tableName = "watch_progress",
    primaryKeys = ["profileId", "contentKey"],
    indices = [Index(value = ["profileId", "completed", "updatedAt"])],
)
data class WatchProgressEntity(
    val contentKey: String,
    val type: ProgressType,
    val itemId: Long,
    val title: String,
    val posterUrl: String?,
    val streamUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
    val completed: Boolean,
    /** Profil, dem der Fortschritt zugeordnet ist (v3; Standardprofil = 1). */
    @ColumnInfo(defaultValue = "1") val profileId: Long = 1,
)

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "0") val isKids: Boolean = false,
)

/** Favorit eines Sender pro Profil (v5). Der Sender-Spalte `channels.isFavorite` ist veraltet und wird nicht mehr gelesen. */
@Entity(
    tableName = "favorites",
    primaryKeys = ["profileId", "channelId"],
    foreignKeys = [
        ForeignKey(ProfileEntity::class, ["id"], ["profileId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ChannelEntity::class, ["id"], ["channelId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["channelId"])],
)
data class FavoriteEntity(
    val profileId: Long,
    val channelId: Long,
    val sortOrder: Int,
)

@Entity(tableName = "reminders", indices = [Index(value = ["programId"], unique = true), Index(value = ["startMs"])])
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programId: Long,
    val channelId: Long,
    val title: String,
    val channelName: String,
    val startMs: Long,
)

@Entity(tableName = "downloads", indices = [Index(value = ["contentKey"]), Index(value = ["createdAt"])])
data class DownloadEntity(
    @PrimaryKey val id: String,
    val contentKey: String,
    val title: String,
    val posterUrl: String?,
    val uri: String,
    val state: DownloadState,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val createdAt: Long,
)
