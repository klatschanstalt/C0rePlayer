package com.c0replayer.core.database.repository

import com.c0replayer.core.common.text.TextNormalizer
import com.c0replayer.core.database.dao.SearchDao
import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.model.SearchResult
import com.c0replayer.core.model.SearchResultType
import com.c0replayer.core.model.SearchResults
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Echtzeit-Suche über alle FTS-Indizes gleichzeitig (Sender, EPG-Sendungen, Filme, Serien). */
@Singleton
class SearchRepository @Inject constructor(
    private val searchDao: SearchDao,
) {
    suspend fun search(query: String, nowMs: Long, limitPerType: Int = 30): SearchResults {
        val match = TextNormalizer.toFtsQuery(query) ?: return SearchResults(query)
        return coroutineScope {
            val channels = async { searchDao.searchChannels(match, limitPerType) }
            val programs = async { searchDao.searchPrograms(match, nowMs, limitPerType) }
            val movies = async { searchDao.searchVod(match, ContentKind.MOVIE, limitPerType) }
            val series = async { searchDao.searchVod(match, ContentKind.SERIES, limitPerType) }
            SearchResults(
                query = query,
                channels = channels.await().map {
                    SearchResult(SearchResultType.CHANNEL, it.id, it.name, it.groupTitle, it.logoUrl)
                },
                programs = programs.await().map {
                    SearchResult(SearchResultType.PROGRAM, it.id, it.title, it.subtitle ?: it.epgChannelId, it.iconUrl, it.startMs)
                },
                movies = movies.await().map {
                    SearchResult(SearchResultType.MOVIE, it.id, it.title, listOfNotNull(it.year?.toString(), it.genre).joinToString(" · "), it.posterUrl)
                },
                series = series.await().map {
                    SearchResult(SearchResultType.SERIES, it.id, it.title, listOfNotNull(it.year?.toString(), it.genre).joinToString(" · "), it.posterUrl)
                },
            )
        }
    }
}
