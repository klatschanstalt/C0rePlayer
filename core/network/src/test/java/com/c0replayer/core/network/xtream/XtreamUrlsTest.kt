package com.c0replayer.core.network.xtream

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class XtreamUrlsTest {

    @Test
    fun `basis-url wird normalisiert`() {
        assertThat(XtreamUrls.normalizeBaseUrl("panel.example.invalid:8080/")).isEqualTo("http://panel.example.invalid:8080")
        assertThat(XtreamUrls.normalizeBaseUrl("  http://panel.example.invalid:8080///  ")).isEqualTo("http://panel.example.invalid:8080")
        assertThat(XtreamUrls.normalizeBaseUrl("https://panel.example.invalid/sub/player_api.php?username=a&password=b"))
            .isEqualTo("https://panel.example.invalid/sub")
        assertThat(XtreamUrls.normalizeBaseUrl("http://panel.example.invalid/get.php?username=a&password=b&type=m3u"))
            .isEqualTo("http://panel.example.invalid")
        assertThat(XtreamUrls.normalizeBaseUrl("http://u:p@panel.example.invalid/proxy/")).isEqualTo("http://panel.example.invalid/proxy")
    }

    @Test
    fun `ungueltige basis-url wirft IllegalArgumentException`() {
        assertThrows(IllegalArgumentException::class.java) { XtreamUrls.normalizeBaseUrl("   ") }
        assertThrows(IllegalArgumentException::class.java) { XtreamUrls.normalizeBaseUrl("ftp://panel.example.invalid") }
    }

    @Test
    fun `stream-urls folgen dem Xtream-Schema`() {
        val base = "panel.example.invalid:8080/"
        assertThat(XtreamUrls.live(base, "user", "pass", 42)).isEqualTo("http://panel.example.invalid:8080/live/user/pass/42.ts")
        assertThat(XtreamUrls.live(base, "user", "pass", 42, "m3u8")).isEqualTo("http://panel.example.invalid:8080/live/user/pass/42.m3u8")
        assertThat(XtreamUrls.movie(base, "user", "pass", 7, ".mkv")).isEqualTo("http://panel.example.invalid:8080/movie/user/pass/7.mkv")
        assertThat(XtreamUrls.series("http://panel.example.invalid/sub/", "user", "pass", "99"))
            .isEqualTo("http://panel.example.invalid/sub/series/user/pass/99.mp4")
        assertThat(XtreamUrls.xmltv(base, "user", "pass"))
            .isEqualTo("http://panel.example.invalid:8080/xmltv.php?username=user&password=pass")
    }

    @Test
    fun `sonderzeichen in Zugangsdaten werden kodiert`() {
        val url = XtreamUrls.live("http://panel.example.invalid", "us er", "p/ss#?", 1)
        assertThat(url).isEqualTo("http://panel.example.invalid/live/us%20er/p%2Fss%23%3F/1.ts")
    }
}
