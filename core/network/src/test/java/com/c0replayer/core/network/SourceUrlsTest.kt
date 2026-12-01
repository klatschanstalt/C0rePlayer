package com.c0replayer.core.network

import com.c0replayer.core.common.url.SourceUrls
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SourceUrlsTest {
    @Test
    fun xtream_placeholderRoundTrip() {
        val url = SourceUrls.xtream(3L, SourceUrls.KIND_LIVE, 101L, "ts")
        assertThat(url).isEqualTo("c0re://source/3/live/101.ts")
        val ref = SourceUrls.parse(url)!!
        assertThat(ref.sourceId).isEqualTo(3L)
        assertThat(ref.kind).isEqualTo("live")
        assertThat(ref.remoteId).isEqualTo("101")
        assertThat(ref.extension).isEqualTo("ts")
    }

    @Test
    fun path_placeholderKeepsQuery() {
        val ref = SourceUrls.parse(SourceUrls.path(4L, "/Videos/m1/stream?static=true"))!!
        assertThat(ref.kind).isEqualTo("path")
        assertThat(ref.rest).isEqualTo("Videos/m1/stream?static=true")
    }

    @Test
    fun parse_rejectsForeignAndMalformed() {
        assertThat(SourceUrls.parse("https://x.example.invalid/a")).isNull()
        assertThat(SourceUrls.parse("c0re://source/abc/live/1.ts")).isNull()
        assertThat(SourceUrls.parse("c0re://source/1/live")).isNull()
    }

    @Test
    fun sanitizeStored_xtreamStreamOnly() {
        val base = "http://panel.example.invalid:8080"
        assertThat(SourceUrls.sanitizeStored("$base/live/user/pass/101.ts", 1, "XTREAM", base, true))
            .isEqualTo("c0re://source/1/live/101.ts")
        assertThat(SourceUrls.sanitizeStored("$base/movie/user/pass/5.mkv", 1, "XTREAM", base, true))
            .isEqualTo("c0re://source/1/movie/5.mkv")
        assertThat(SourceUrls.sanitizeStored("$base/series/user/pass/9.mp4", 1, "XTREAM", base, true))
            .isEqualTo("c0re://source/1/series/9.mp4")
        // Logos von Drittanbietern dürfen nicht umgeschrieben werden
        assertThat(SourceUrls.sanitizeStored("http://img.example.invalid/live/a/b/c.png", 1, "XTREAM", base, false)).isNull()
        assertThat(SourceUrls.sanitizeStored("c0re://source/1/live/101.ts", 1, "XTREAM", base, true)).isNull()
    }

    @Test
    fun sanitizeStored_plexJellyfinEmbyTokens() {
        val plex = "http://plex.example.invalid:32400"
        assertThat(SourceUrls.sanitizeStored("$plex/library/parts/5/1/file.mkv?X-Plex-Token=secret", 2, "PLEX", plex, true))
            .isEqualTo("c0re://source/2/path/library/parts/5/1/file.mkv")
        assertThat(SourceUrls.sanitizeStored("$plex/library/metadata/1/thumb/2?X-Plex-Token=secret", 2, "PLEX", "$plex/", false))
            .isEqualTo("c0re://source/2/path/library/metadata/1/thumb/2")
        val jf = "https://jf.example.invalid"
        assertThat(SourceUrls.sanitizeStored("$jf/Videos/m1/stream?static=true&api_key=secret", 3, "JELLYFIN", jf, true))
            .isEqualTo("c0re://source/3/path/Videos/m1/stream?static=true")
        assertThat(SourceUrls.sanitizeStored("$jf/Videos/m1/stream?ApiKey=secret&static=true", 4, "EMBY", jf, true))
            .isEqualTo("c0re://source/4/path/Videos/m1/stream?static=true")
        // tokenlose Bilder bleiben unverändert
        assertThat(SourceUrls.sanitizeStored("$jf/Items/m1/Images/Primary?tag=t", 3, "JELLYFIN", jf, false)).isNull()
        // M3U/Stremio werden nicht angefasst
        assertThat(SourceUrls.sanitizeStored("http://h.example.invalid/a?api_key=x", 5, "M3U", "http://h.example.invalid", true)).isNull()
    }

    @Test
    fun stripCredentialParams_keepsOthers() {
        assertThat(SourceUrls.stripCredentialParams("https://h.example.invalid/a?x=1&api_key=s&y=2")).isEqualTo("https://h.example.invalid/a?x=1&y=2")
        assertThat(SourceUrls.stripCredentialParams("https://h.example.invalid/a?X-Plex-Token=s")).isEqualTo("https://h.example.invalid/a")
    }
}
