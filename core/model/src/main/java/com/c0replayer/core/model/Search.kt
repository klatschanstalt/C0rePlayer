package com.c0replayer.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SearchResultType { CHANNEL, PROGRAM, MOVIE, SERIES }

@Serializable
data class SearchResult(
    val type: SearchResultType,
    val id: Long,
    val title: String,
    val subtitle: String? = null,
    val imageUrl: String? = null,
    val startMs: Long? = null,
)

@Serializable
data class SearchResults(
    val query: String,
    val channels: List<SearchResult> = emptyList(),
    val programs: List<SearchResult> = emptyList(),
    val movies: List<SearchResult> = emptyList(),
    val series: List<SearchResult> = emptyList(),
) {
    val isEmpty: Boolean get() = channels.isEmpty() && programs.isEmpty() && movies.isEmpty() && series.isEmpty()
}
