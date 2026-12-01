package com.c0replayer.core.parsers.m3u

import com.c0replayer.core.model.ContentKind

data class M3uHeader(
    val epgUrls: List<String> = emptyList(),
    val catchup: String? = null,
    val catchupDays: Int? = null,
    val catchupSource: String? = null,
    val userAgent: String? = null,
    /** `true`, wenn die Datei mit einer `#EXTM3U`-Zeile begann. */
    val declared: Boolean = false,
)

data class M3uEntry(
    val title: String,
    val url: String,
    val durationSec: Long = -1,
    val tvgId: String? = null,
    val tvgName: String? = null,
    val tvgLogo: String? = null,
    val groupTitle: String? = null,
    val channelNumber: Int? = null,
    val catchup: String? = null,
    val catchupDays: Int? = null,
    val catchupSource: String? = null,
    val timeshiftHours: Int? = null,
    val userAgent: String? = null,
    val referrer: String? = null,
    val kind: ContentKind = ContentKind.LIVE,
)
