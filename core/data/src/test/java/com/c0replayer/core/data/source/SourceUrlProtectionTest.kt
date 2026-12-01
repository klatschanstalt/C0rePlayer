package com.c0replayer.core.data.source

import com.c0replayer.core.model.SourceType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SourceUrlProtectionTest {
    private val getPhp = "https://host.example.invalid:8080/get.php?username=alice&password=s3cret&type=m3u_plus"

    @Test
    fun credentialUrlsAreSensitiveAndDisplayHasNoSecrets() {
        assertThat(SourceUrlProtection.isSensitive(SourceType.M3U, getPhp)).isTrue()
        val p = SourceUrlProtection.protect(SourceType.M3U, getPhp, null)
        assertThat(p.displayUrl).doesNotContain("alice")
        assertThat(p.displayUrl).doesNotContain("s3cret")
        assertThat(p.displayUrl).startsWith("https://host.example.invalid:8080/get.php")
        assertThat(p.secrets?.url).isEqualTo(getPhp)
    }

    @Test
    fun userinfoAndTokenPathsAreSensitive() {
        assertThat(SourceUrlProtection.isSensitive(SourceType.M3U, "https://u:p@host.example.invalid/list.m3u")).isTrue()
        assertThat(SourceUrlProtection.isSensitive(SourceType.M3U, "https://host.example.invalid/live/alice/s3cret/1.ts")).isTrue()
        assertThat(SourceUrlProtection.isSensitive(SourceType.M3U, "https://host.example.invalid/a1b2c3d4e5f6a7b8c9d0/list.m3u")).isTrue()
        val display = SourceUrlProtection.displayUrl("https://u:p@host.example.invalid/live/alice/s3cret/1.ts")
        assertThat(display).isEqualTo("https://host.example.invalid/…")
    }

    @Test
    fun plainUrlsStayUntouched() {
        val url = "https://host.example.invalid/playlist.m3u"
        assertThat(SourceUrlProtection.isSensitive(SourceType.M3U, url)).isFalse()
        val p = SourceUrlProtection.protect(SourceType.M3U, url, "https://host.example.invalid/epg.xml")
        assertThat(p.displayUrl).isEqualTo(url)
        assertThat(p.displayEpgUrl).isEqualTo("https://host.example.invalid/epg.xml")
        assertThat(p.secrets).isNull()
        assertThat(SourceUrlProtection.isSensitive(SourceType.XTREAM, "http://192.168.1.5:8080")).isFalse()
    }

    @Test
    fun displayUrlsAreNeverSensitiveAgain() {
        val samples = listOf(
            getPhp,
            "https://u:p@host.example.invalid/live/alice/s3cret/1.ts",
            "https://host.example.invalid/abcdef0123456789abcdef/manifest.json",
        )
        samples.forEach { url ->
            val display = SourceUrlProtection.displayUrl(url)
            assertThat(SourceUrlProtection.isDisplayUrl(display) || !SourceUrlProtection.isSensitive(SourceType.M3U, display)).isTrue()
            assertThat(SourceUrlProtection.isSensitive(SourceType.M3U, display)).isFalse()
        }
    }

    @Test
    fun stremioManifestWithConfigPathIsHidden() {
        val url = "https://addon.example.invalid/eyJjb25maWciOiJ4In0/manifest.json"
        assertThat(SourceUrlProtection.isSensitive(SourceType.STREMIO, url)).isTrue()
        val p = SourceUrlProtection.protect(SourceType.STREMIO, url, null)
        assertThat(p.displayUrl).isEqualTo("https://addon.example.invalid/…")
        assertThat(SourceUrlProtection.isSensitive(SourceType.STREMIO, "https://addon.example.invalid/manifest.json")).isFalse()
    }
}
