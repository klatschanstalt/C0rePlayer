package com.c0replayer.core.data.transfer

import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SourceTransferTest {
    private val source = SourceConfig(
        id = 7, name = "Mein Server", type = SourceType.XTREAM,
        url = "https://user:pw@tv.example.invalid:8080/base?token=abc", username = "alice",
        epgUrl = "https://epg.example.invalid/x.xml?key=1", userAgent = "UA/1", epgOffsetMinutes = 30,
    )
    private val creds = SourceCredentials(password = "geheim")

    @Test
    fun plainRoundtripOmitsSecrets() {
        val text = SourceTransfer.encode(source, creds, includeCredentials = false)
        assertThat(SourceTransfer.kindOf(text)).isEqualTo(SourceTransfer.Kind.PLAIN)
        assertThat(text).doesNotContain("geheim")
        val result = SourceTransfer.decode(text) as SourceTransfer.DecodeResult.Success
        val s = result.transferred.source
        assertThat(s.id).isEqualTo(0)
        assertThat(s.name).isEqualTo("Mein Server")
        assertThat(s.url).isEqualTo("https://tv.example.invalid:8080/base")
        assertThat(s.username).isNull()
        assertThat(s.epgUrl).isEqualTo("https://epg.example.invalid/x.xml")
        assertThat(s.epgOffsetMinutes).isEqualTo(30)
        assertThat(result.transferred.credentials).isNull()
    }

    @Test
    fun encryptedRoundtripWithCredentials() {
        val code = SourceTransfer.newCode()
        assertThat(code).matches("[0-9A-HJKMNP-TV-Z]{12}")
        val text = SourceTransfer.encode(source, creds, includeCredentials = true, code = code.toCharArray())
        assertThat(SourceTransfer.kindOf(text)).isEqualTo(SourceTransfer.Kind.ENCRYPTED)
        assertThat(text).doesNotContain("alice")
        val result = SourceTransfer.decode(text, code.toCharArray()) as SourceTransfer.DecodeResult.Success
        assertThat(result.transferred.source.username).isEqualTo("alice")
        assertThat(result.transferred.source.url).isEqualTo(source.url)
        assertThat(result.transferred.credentials?.password).isEqualTo("geheim")
    }

    @Test
    fun wrongOrMissingCodeIsRejected() {
        val text = SourceTransfer.encode(source, creds, includeCredentials = true, code = "12345678ABCD".toCharArray())
        assertThat(SourceTransfer.decode(text, "00000000ABCD".toCharArray())).isEqualTo(SourceTransfer.DecodeResult.WrongCode)
        assertThat(SourceTransfer.decode(text, null)).isEqualTo(SourceTransfer.DecodeResult.WrongCode)
    }

    @Test(expected = IllegalArgumentException::class)
    fun encryptedWithoutCodeFails() {
        SourceTransfer.encode(source, creds, includeCredentials = true, code = null)
    }

    @Test
    fun foreignContentIsInvalid() {
        listOf(
            "", "https://example.invalid/", "WIFI:S:x;T:WPA;P:y;;", "C0RP-SRC1P:", "C0RP-SRC1P:!!!nicht-base64",
            "C0RP-SRC1P:" + "e30", "C0RP-SRC1E:AAAA", "C0RP-SRC1P:" + "x".repeat(9_000),
        ).forEach { text ->
            assertThat(SourceTransfer.decode(text, "12345678ABCD".toCharArray())).isEqualTo(SourceTransfer.DecodeResult.Invalid)
        }
    }

    @Test
    fun nonHttpUrlIsInvalid() {
        val bad = source.copy(url = "file:///etc/passwd")
        val text = SourceTransfer.encode(bad, null, includeCredentials = false)
        assertThat(SourceTransfer.decode(text)).isEqualTo(SourceTransfer.DecodeResult.Invalid)
    }

    @Test
    fun normalizeCodeStripsSeparators() {
        assertThat(SourceTransfer.normalizeCode(" 1234-5678 ")).isEqualTo("12345678")
        assertThat(SourceTransfer.normalizeCode("abcd-efgh jkmn")).isEqualTo("ABCDEFGHJKMN")
        assertThat(SourceTransfer.formatCode("ABCDEFGHJKMN")).isEqualTo("ABCD-EFGH-JKMN")
    }

    private fun plainUrl(src: SourceConfig): String {
        val r = SourceTransfer.decode(SourceTransfer.encode(src, null, includeCredentials = false)) as SourceTransfer.DecodeResult.Success
        return r.transferred.source.url
    }

    @Test
    fun structuredTypesShareOnlyBaseWithoutPathTokens() {
        val x = source.copy(url = "https://u:p@tv.example.invalid:8080/aB3dE5gH7jK9mN1pQ3/live?x=1#f")
        assertThat(plainUrl(x)).isEqualTo("https://tv.example.invalid:8080")
        assertThat(plainUrl(source.copy(type = SourceType.PLEX, url = "https://plex.example.invalid:32400/token/abc"))).isEqualTo("https://plex.example.invalid:32400")
        assertThat(plainUrl(source.copy(type = SourceType.JELLYFIN, url = "https://jf.example.invalid/jellyfin"))).isEqualTo("https://jf.example.invalid/jellyfin")
    }

    @Test
    fun ipv6AndPortsAreKept() {
        assertThat(plainUrl(source.copy(url = "http://[2001:db8::1]:8096/base?api_key=1"))).isEqualTo("http://[2001:db8::1]:8096/base")
    }

    @Test
    fun suspiciousPathsBlockPlainForUnstructuredTypes() {
        val m3u = source.copy(type = SourceType.M3U, epgUrl = null)
        listOf(
            "https://h.example.invalid/get.php?username=a&password=b",
            "https://h.example.invalid/a1b2c3d4e5f6a7b8c9d0/list.m3u",
            "https://h.example.invalid/live/user/pass/1.ts",
            "https://h.example.invalid/token/list.m3u",
            "https://h.example.invalid/YWJjZGVmZ2hpamtsbW5vcA%3D%3D/list.m3u",
            "not a url",
        ).forEach { u ->
            val src = m3u.copy(url = u)
            assertThat(SourceTransfer.isPlainShareAllowed(src)).isFalse()
            runCatching { SourceTransfer.encode(src, null, includeCredentials = false) }
                .also { assertThat(it.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java) }
        }
    }

    @Test
    fun harmlessUnstructuredUrlStaysPlain() {
        val m3u = source.copy(type = SourceType.M3U, url = "https://h.example.invalid:8443/playlists/main.m3u?x=1", epgUrl = null)
        assertThat(SourceTransfer.isPlainShareAllowed(m3u)).isTrue()
        assertThat(plainUrl(m3u)).isEqualTo("https://h.example.invalid:8443/playlists/main.m3u")
        assertThat(SourceTransfer.isPlainShareAllowed(m3u.copy(epgUrl = "https://e.example.invalid/auth/x.xml"))).isFalse()
    }

    @Test
    fun suspiciousEpgIsDroppedForStructuredTypes() {
        val x = source.copy(epgUrl = "https://e.example.invalid/key/x.xml")
        val r = SourceTransfer.decode(SourceTransfer.encode(x, null, includeCredentials = false)) as SourceTransfer.DecodeResult.Success
        assertThat(r.transferred.source.epgUrl).isNull()
    }
}
