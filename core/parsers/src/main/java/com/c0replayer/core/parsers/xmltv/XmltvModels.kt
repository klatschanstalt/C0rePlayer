package com.c0replayer.core.parsers.xmltv

sealed interface XmltvItem

data class XmltvChannel(
    val id: String,
    val displayNames: List<String>,
    val iconUrl: String?,
) : XmltvItem

data class XmltvProgramme(
    val channelId: String,
    val startMs: Long,
    val endMs: Long,
    val title: String,
    val subtitle: String?,
    val description: String?,
    val categories: List<String>,
    val iconUrl: String?,
    val episodeNum: String?,
    val isLiveFlag: Boolean,
    val isPremiere: Boolean,
) : XmltvItem
