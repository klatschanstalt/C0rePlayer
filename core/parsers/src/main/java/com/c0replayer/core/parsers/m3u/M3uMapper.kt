package com.c0replayer.core.parsers.m3u

import com.c0replayer.core.common.id.StableId
import com.c0replayer.core.model.CatchupType
import com.c0replayer.core.model.Category
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.UserAgents
import com.c0replayer.core.model.VodItem

/** Wandelt M3U-Einträge in Domain-Modelle mit stabilen IDs um (idempotenter Re-Import). */
object M3uMapper {
    const val UNCATEGORIZED = "Ohne Kategorie"

    fun categoryId(sourceId: Long, kind: ContentKind, group: String?): Long =
        StableId.of(sourceId, "cat", kind.name, group ?: UNCATEGORIZED)

    fun category(sourceId: Long, kind: ContentKind, group: String?, order: Int) = Category(
        id = categoryId(sourceId, kind, group),
        sourceId = sourceId,
        remoteId = group ?: UNCATEGORIZED,
        name = group ?: UNCATEGORIZED,
        kind = kind,
        sortOrder = order,
    )

    /** Schlüssel: tvg-id + URL, damit gleichnamige Sender mit unterschiedlichen Streams getrennt bleiben. */
    fun remoteKey(entry: M3uEntry): String = entry.url

    fun toChannel(sourceId: Long, entry: M3uEntry, order: Int): Channel {
        val catchupType = parseCatchupType(entry.catchup, entry.timeshiftHours)
        val days = entry.catchupDays ?: entry.timeshiftHours?.let { (it + 23) / 24 } ?: if (catchupType != CatchupType.NONE) 1 else 0
        return Channel(
            id = StableId.of(sourceId, "live", remoteKey(entry)),
            sourceId = sourceId,
            categoryId = categoryId(sourceId, ContentKind.LIVE, entry.groupTitle),
            remoteId = remoteKey(entry),
            name = entry.title,
            number = entry.channelNumber,
            logoUrl = entry.tvgLogo,
            streamUrl = entry.url,
            epgChannelId = entry.tvgId ?: entry.tvgName,
            groupTitle = entry.groupTitle,
            catchupType = catchupType,
            catchupDays = days,
            catchupSource = entry.catchupSource,
            sortOrder = order,
            userAgent = UserAgents.sanitize(entry.userAgent.orEmpty()),
            referrer = entry.referrer?.trim()?.takeIf { it.isNotEmpty() && it.none(Char::isISOControl) },
        )
    }

    fun toVod(sourceId: Long, entry: M3uEntry, addedAt: Long): VodItem = VodItem(
        id = StableId.of(sourceId, entry.kind.name, remoteKey(entry)),
        sourceId = sourceId,
        categoryId = categoryId(sourceId, entry.kind, entry.groupTitle),
        remoteId = remoteKey(entry),
        kind = entry.kind,
        title = entry.title,
        posterUrl = entry.tvgLogo,
        genre = entry.groupTitle,
        durationSec = entry.durationSec.takeIf { it > 0 },
        streamUrl = entry.url,
        containerExtension = entry.url.substringBefore('?').substringAfterLast('.', "").ifEmpty { null },
        addedAt = addedAt,
        userAgent = UserAgents.sanitize(entry.userAgent.orEmpty()),
        referrer = entry.referrer?.trim()?.takeIf { it.isNotEmpty() && it.none(Char::isISOControl) },
    )

    fun parseCatchupType(raw: String?, timeshift: Int? = null): CatchupType = when (raw?.trim()?.lowercase()) {
        null, "" -> if (timeshift != null && timeshift > 0) CatchupType.SHIFT else CatchupType.NONE
        "default" -> CatchupType.DEFAULT
        "append" -> CatchupType.APPEND
        "shift", "timeshift" -> CatchupType.SHIFT
        "flussonic", "flussonic-hls", "flussonic-ts", "fs" -> CatchupType.FLUSSONIC
        "xc", "xtream" -> CatchupType.XTREAM
        else -> CatchupType.NONE
    }
}
