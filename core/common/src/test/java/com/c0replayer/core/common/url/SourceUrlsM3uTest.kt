package com.c0replayer.core.common.url

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SourceUrlsM3uTest {
    @Test
    fun xtreamPath_isReplacedByTokens() {
        val t = SourceUrls.sanitizeM3uUrl("http://host.example.invalid:8080/movie/alice/geheim/42.mkv")!!
        assertThat(t.credentials).isEqualTo(SourceUrls.EmbeddedCredentials("alice", "geheim"))
        assertThat(t.template).isEqualTo("http://host.example.invalid:8080/movie/__c0user__/__c0pass__/42.mkv")
    }

    @Test
    fun userinfo_isReplacedByTokens() {
        val t = SourceUrls.sanitizeM3uUrl("https://bob:pw@host.example.invalid/stream/1.ts")!!
        assertThat(t.credentials).isEqualTo(SourceUrls.EmbeddedCredentials("bob", "pw"))
        assertThat(t.template).isEqualTo("https://__c0user__:__c0pass__@host.example.invalid/stream/1.ts")
    }

    @Test
    fun queryCredentials_areReplacedByTokens() {
        val t = SourceUrls.sanitizeM3uUrl("http://host.example.invalid/play?username=carl&password=pw&type=ts")!!
        assertThat(t.credentials).isEqualTo(SourceUrls.EmbeddedCredentials("carl", "pw"))
        assertThat(t.template).isEqualTo("http://host.example.invalid/play?username=__c0user__&password=__c0pass__&type=ts")
    }

    @Test
    fun plainUrl_isLeftAlone() {
        assertThat(SourceUrls.sanitizeM3uUrl("https://host.example.invalid/live/channel.m3u8")).isNull()
        assertThat(SourceUrls.sanitizeM3uUrl("rtmp://u:p@host.example.invalid/live")).isNull()
    }

    @Test
    fun placeholder_roundTripsThroughResolve() {
        val original = "http://host.example.invalid:8080/live/alice/geheim/7.ts?x=1"
        val t = SourceUrls.sanitizeM3uUrl(original)!!
        val placeholder = SourceUrls.m3u(5, t.template)
        assertThat(placeholder).doesNotContain("geheim")
        val ref = SourceUrls.parse(placeholder)!!
        assertThat(ref.kind).isEqualTo(SourceUrls.KIND_M3U)
        assertThat(SourceUrls.resolveM3u(ref.rest, "alice", "geheim")).isEqualTo(original)
    }
}
