package com.c0replayer.core.common.url

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ExternalPlaybackUrlsTest {
    @Test
    fun credentialsInUserinfo() {
        assertThat(ExternalPlaybackUrls.containsCredentials("http://u:p@host.example/stream.ts")).isTrue()
    }

    @Test
    fun credentialsInQuery() {
        assertThat(ExternalPlaybackUrls.containsCredentials("http://host.example/get.php?username=a&password=b")).isTrue()
        assertThat(ExternalPlaybackUrls.containsCredentials("https://host.example/v?X-Plex-Token=abc")).isTrue()
        assertThat(ExternalPlaybackUrls.containsCredentials("https://host.example/v?id=3&API_KEY=abc")).isTrue()
    }

    @Test
    fun credentialsInXtreamPath() {
        assertThat(ExternalPlaybackUrls.containsCredentials("http://host.example:8080/live/user/pass/101.ts")).isTrue()
        assertThat(ExternalPlaybackUrls.containsCredentials("http://host.example/movie/user/pass/5.mkv")).isTrue()
    }

    @Test
    fun plainUrlsHaveNoCredentials() {
        assertThat(ExternalPlaybackUrls.containsCredentials("https://host.example/live/101.ts")).isFalse()
        assertThat(ExternalPlaybackUrls.containsCredentials("https://host.example/a.m3u8?quality=hd")).isFalse()
        assertThat(ExternalPlaybackUrls.containsCredentials("https://host.example/path#user@frag")).isFalse()
        assertThat(ExternalPlaybackUrls.containsCredentials("")).isFalse()
    }

    @Test
    fun launchableRules() {
        assertThat(ExternalPlaybackUrls.isLaunchable("https://host.example/a.m3u8")).isTrue()
        assertThat(ExternalPlaybackUrls.isLaunchable("RTSP://host.example/a")).isTrue()
        assertThat(ExternalPlaybackUrls.isLaunchable("file:///tmp/a.mkv")).isTrue()
        assertThat(ExternalPlaybackUrls.isLaunchable("--fullscreen")).isFalse()
        assertThat(ExternalPlaybackUrls.isLaunchable("-https://host.example")).isFalse()
        assertThat(ExternalPlaybackUrls.isLaunchable("ftp://host.example/a")).isFalse()
        assertThat(ExternalPlaybackUrls.isLaunchable("c0re://source/1/live/1.ts")).isFalse()
        assertThat(ExternalPlaybackUrls.isLaunchable("http://host.example/a b")).isFalse()
        assertThat(ExternalPlaybackUrls.isLaunchable("http://host.example/a\n--x")).isFalse()
        assertThat(ExternalPlaybackUrls.isLaunchable("")).isFalse()
        assertThat(ExternalPlaybackUrls.isLaunchable("/etc/passwd")).isFalse()
    }
}
