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
}
