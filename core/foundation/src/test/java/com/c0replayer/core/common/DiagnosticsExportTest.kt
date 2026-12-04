package com.c0replayer.core.common

import com.c0replayer.core.common.diag.DiagnosticsFormatter
import com.c0replayer.core.common.diag.DiagnosticsSanitizer
import com.c0replayer.core.common.diag.DiagnosticsSection
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DiagnosticsExportTest {
    @Test
    fun urlsAndCredentialsAreRemoved() {
        val out = DiagnosticsSanitizer.sanitize("open http://host.example/live/user1/pass1/12.ts and https://x.example/?api_key=abc")
        assertThat(out).doesNotContain("host.example")
        assertThat(out).doesNotContain("user1")
        assertThat(out).doesNotContain("abc")
        assertThat(out).contains("<url>")
    }

    @Test
    fun homeDirectoriesBecomeTilde() {
        assertThat(DiagnosticsSanitizer.sanitize("/home/alice/.config/x")).isEqualTo("~/.config/x")
        assertThat(DiagnosticsSanitizer.sanitize("C:\\Users\\Bob\\AppData")).isEqualTo("~\\AppData")
        assertThat(DiagnosticsSanitizer.sanitize("/data/me/files/a", homeDir = "/data/me")).isEqualTo("~/files/a")
    }

    @Test
    fun userNameAndEmailAreMasked() {
        val out = DiagnosticsSanitizer.sanitize("device of carol (carol@mail.example)", userName = "carol")
        assertThat(out).doesNotContain("carol")
        assertThat(out).contains("<user>")
    }

    @Test
    fun versionsAreKept() {
        assertThat(DiagnosticsSanitizer.sanitize("mpv 0.37.0 ffmpeg 6.1.1")).isEqualTo("mpv 0.37.0 ffmpeg 6.1.1")
    }

    private val sections = listOf(
        DiagnosticsSection("System", listOf("OS" to "Linux \"x\""), listOf("a", "b\\c")),
    )

    @Test
    fun textFormat() {
        val text = DiagnosticsFormatter.toText("Report", sections) { it }
        assertThat(text).contains("== System ==")
        assertThat(text).contains("OS: Linux \"x\"")
        assertThat(text).contains("- a")
    }

    @Test
    fun jsonFormatEscapes() {
        val json = DiagnosticsFormatter.toJson("Report", sections) { it }
        assertThat(json).isEqualTo(
            """{"report":"Report","sections":[{"title":"System","entries":{"OS":"Linux \"x\""},"items":["a","b\\c"]}]}""",
        )
    }

    @Test
    fun exportAppliesSanitizer() {
        val json = DiagnosticsFormatter.toJson("R", listOf(DiagnosticsSection("S", listOf("p" to "/home/dave/x")))) {
            DiagnosticsSanitizer.sanitize(it)
        }
        assertThat(json).doesNotContain("dave")
    }
}
