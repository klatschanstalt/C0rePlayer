package com.c0replayer.core.common

import com.c0replayer.core.common.crash.CrashEnvironment
import com.c0replayer.core.common.crash.CrashReportFormatter
import com.c0replayer.core.common.crash.SensitiveDataRedactor
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CrashReportTest {
    @Test
    fun redactsXtreamPathsQueryParamsUserInfoAndHeaders() {
        val text = """
            Unable to connect to http://host.example.invalid:8080/live/meinuser/geheim123/4711.ts
            GET https://host.example.invalid/player_api.php?username=meinuser&password=geheim123&action=get_live_streams
            https://u1:p@ss@cdn.example.invalid/a.m3u8 and http://x.example.invalid/movie/a/b/1.mkv
            https://plex.example.invalid/library/parts/1/file?X-Plex-Token=abcDEF123&download=1
            Authorization: Bearer tokenXYZ
        """.trimIndent()
        val redacted = SensitiveDataRedactor.redact(text)
        listOf("meinuser", "geheim123", "abcDEF123", "tokenXYZ", "u1:p").forEach { secret ->
            assertThat(redacted).doesNotContain(secret)
        }
        assertThat(redacted).contains("/live/***/***/4711.ts")
        assertThat(redacted).contains("username=***&password=***&action=get_live_streams")
        assertThat(redacted).contains("/movie/***/***/1.mkv")
        assertThat(redacted).contains("host.example.invalid:8080")
    }

    @Test
    fun redactsXtreamShortFormWithExactlyThreeSegments() {
        assertThat(SensitiveDataRedactor.redact("Fehler: http://host.example.invalid:8080/meinuser/geheim123/4711.ts (Quelle)"))
            .isEqualTo("Fehler: http://host.example.invalid:8080/***/***/4711.ts (Quelle)")
        assertThat(SensitiveDataRedactor.redact("https://host.example.invalid/meinuser/geheim123/12"))
            .isEqualTo("https://host.example.invalid/***/***/12")
        assertThat(SensitiveDataRedactor.redact("https://host.example.invalid/meinuser/geheim123/12.m3u8?x=1"))
            .isEqualTo("https://host.example.invalid/***/***/12.m3u8?x=1")
        listOf(
            "https://host.example.invalid/a/b/c/12",
            "https://host.example.invalid/a/12.ts",
            "https://host.example.invalid/a/b/name.ts",
            "https://host.example.invalid/a/b/12/extra",
        ).forEach { assertThat(SensitiveDataRedactor.redact(it)).isEqualTo(it) }
    }

    @Test
    fun appErrorFrom_redactsExceptionMessages() {
        val network = AppError.from(java.io.IOException("Fehler bei http://host.example.invalid/meinuser/geheim123/4711.ts"))
        val unknown = AppError.from(IllegalStateException("GET https://host.example.invalid/get.php?username=meinuser&password=geheim123"))
        val validation = AppError.from(IllegalArgumentException("http://meinuser:geheim123@host.example.invalid/list.m3u"))
        val timeout = AppError.from(java.net.SocketTimeoutException("timeout http://host.example.invalid/live/meinuser/geheim123/1.ts"))
        listOf(network, unknown, validation, timeout).forEach { error ->
            assertThat(error.message).doesNotContain("meinuser")
            assertThat(error.message).doesNotContain("geheim123")
        }
        assertThat(network).isInstanceOf(AppError.Network::class.java)
        assertThat(timeout).isInstanceOf(AppError.Timeout::class.java)
        assertThat(validation).isInstanceOf(AppError.Validation::class.java)
        assertThat(AppError.from(RuntimeException()).message).isEqualTo("RuntimeException")
    }

    @Test
    fun leavesHarmlessTextUntouched() {
        val text = "java.lang.IllegalStateException: Player released\n\tat a.b.C.play(C.kt:42)"
        assertThat(SensitiveDataRedactor.redact(text)).isEqualTo(text)
    }

    @Test
    fun formatContainsHeaderStackAndCausesRedacted() {
        val cause = java.io.IOException("Response code 403 for http://h.example.invalid/live/u/p/1.ts")
        val error = IllegalStateException("Wiedergabe fehlgeschlagen", cause)
        val report = CrashReportFormatter.format(
            throwable = error,
            threadName = "main",
            environment = CrashEnvironment("1.0.0 (1) com.c0replayer.mobile", "15", 35, "Google Pixel 8"),
            timeMs = 0L,
            fatal = true,
        )
        assertThat(report).startsWith("C0rePlayer – Absturzbericht")
        assertThat(report).contains("Zeit: 1970-01-01 00:00:00 UTC")
        assertThat(report).contains("Android: 15 (API 35)")
        assertThat(report).contains("Thread: main")
        assertThat(report).contains("java.lang.IllegalStateException: Wiedergabe fehlgeschlagen")
        assertThat(report).contains("Caused by: java.io.IOException")
        assertThat(report).contains("/live/***/***/1.ts")
        assertThat(report).doesNotContain("/live/u/p/")
    }

    @Test
    fun nonFatalHeaderAndLengthLimit() {
        val deep = (1..1_000).fold(RuntimeException("root") as Throwable) { acc, i -> RuntimeException("Ebene $i", acc) }
        val report = CrashReportFormatter.format(deep, "worker", CrashEnvironment("v", "15", 35, "d"), 0L, fatal = false)
        assertThat(report).startsWith("C0rePlayer – Fehlerbericht (nicht fatal)")
        assertThat(report.length).isAtMost(CrashReportFormatter.MAX_LENGTH + 20)
        assertThat(report).endsWith("… (gekürzt)")
    }
}
