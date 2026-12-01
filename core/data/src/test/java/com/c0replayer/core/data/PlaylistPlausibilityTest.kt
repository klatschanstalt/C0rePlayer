package com.c0replayer.core.data

import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.url.SourceUrls
import com.c0replayer.core.data.sync.PlaylistPlausibility
import com.c0replayer.core.data.sync.StreamUrlResolver
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlaylistPlausibilityTest {
    private fun bad(text: String, type: String? = null) =
        PlaylistPlausibility.looksLikeNonPlaylist(text.toByteArray(), contentType = type)

    @Test
    fun htmlAndJsonAreRejected() {
        assertThat(bad("<!DOCTYPE html><html></html>")).isTrue()
        assertThat(bad("  \n<html><body>403</body></html>")).isTrue()
        assertThat(bad("{\"error\":\"denied\"}")).isTrue()
        assertThat(bad("irgendwas", "text/html; charset=utf-8")).isTrue()
    }

    @Test
    fun playlistsAreAccepted() {
        assertThat(bad("#EXTM3U\n#EXTINF:-1,A\nhttp://x.example.invalid/1.ts")).isFalse()
        assertThat(bad("#EXTINF:-1,A\nhttp://x.example.invalid/1.ts")).isFalse()
        assertThat(bad("#EXTM3U", "text/html")).isFalse()
    }

    @Test
    fun m3uPlaceholder_resolvesWithStoredCredentials() {
        val src = SourceConfig(id = 5, name = "S", type = SourceType.M3U, url = "http://list.example.invalid/x.m3u")
        val template = SourceUrls.sanitizeM3uUrl("http://h.example.invalid/live/u1/p1/3.ts")!!.template
        val ref = SourceUrls.parse(SourceUrls.m3u(5, template))!!
        val ok = StreamUrlResolver.build(ref, src, "p1", null, "u1")
        assertThat((ok as AppResult.Success).data).isEqualTo("http://h.example.invalid/live/u1/p1/3.ts")
        assertThat(StreamUrlResolver.build(ref, src, null, null, null)).isInstanceOf(AppResult.Error::class.java)
    }
}
