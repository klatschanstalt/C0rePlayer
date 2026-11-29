package com.c0replayer.core.network

import com.c0replayer.core.model.ContentKind
import com.c0replayer.core.network.json.C0reNetworkJson
import com.c0replayer.core.network.json.ExternalIds
import com.c0replayer.core.network.mediabrowser.MediaBrowserItem
import com.c0replayer.core.network.stremio.StremioMeta
import com.c0replayer.core.network.stremio.StremioMapper
import com.c0replayer.core.network.xtream.XtreamMapper
import com.c0replayer.core.network.xtream.XtreamSeries
import com.c0replayer.core.network.xtream.XtreamVodStream
import com.c0replayer.core.network.xtream.XtreamCredentials
import com.c0replayer.core.network.plex.PlexMetadata
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ExternalIdsTest {
    @Test
    fun parsesAllSourceFormats() {
        assertThat(ExternalIds.fromPlexGuids(listOf("imdb://tt0133093", "tmdb://603", "tvdb://1"))).isEqualTo(ExternalIds("tt0133093", 603))
        assertThat(ExternalIds.fromProviderIds(mapOf("IMDB" to "tt0944947", "Tmdb" to "1399"))).isEqualTo(ExternalIds("tt0944947", 1399))
        assertThat(ExternalIds.fromStremioId("tt0944947:1:2")).isEqualTo(ExternalIds(imdb = "tt0944947"))
        assertThat(ExternalIds.fromStremioId("tmdb:603")).isEqualTo(ExternalIds(tmdb = 603))
        assertThat(ExternalIds.fromStremioId("kitsu:123")).isEqualTo(ExternalIds())
        assertThat(ExternalIds.imdbOrNull("123")).isNull()
        assertThat(ExternalIds.tmdbOrNull("0")).isNull()
    }

    @Test
    fun mappersCarryExternalIds() {
        val json = C0reNetworkJson.default
        val creds = XtreamCredentials("http://x.example.invalid", "u", "p")
        val vod = json.decodeFromString(XtreamVodStream.serializer(), """{"stream_id":1,"name":"M","tmdb":"603"}""")
        assertThat(XtreamMapper.toMovie(vod, 1, creds)!!.tmdbId).isEqualTo(603L)
        val series = json.decodeFromString(XtreamSeries.serializer(), """{"series_id":2,"name":"S","tmdb_id":1399}""")
        assertThat(XtreamMapper.toSeries(series, 1)!!.tmdbId).isEqualTo(1399L)

        val plex = json.decodeFromString(PlexMetadata.serializer(), """{"ratingKey":"5","type":"movie","title":"M","Guid":[{"id":"imdb://tt0133093"}]}""")
        assertThat(plex.externalIds.imdb).isEqualTo("tt0133093")

        val mb = json.decodeFromString(MediaBrowserItem.serializer(), """{"Id":"a","Name":"M","Type":"Movie","ProviderIds":{"Tmdb":"603"}}""")
        assertThat(ExternalIds.fromProviderIds(mb.providerIds).tmdb).isEqualTo(603L)

        val meta = StremioMeta(id = "tt0133093", type = "movie", name = "Matrix")
        val item = StremioMapper.toVodItem(meta, 1, "https://addon.example.invalid")!!
        assertThat(item.kind).isEqualTo(ContentKind.MOVIE)
        assertThat(item.imdbId).isEqualTo("tt0133093")
    }
}
