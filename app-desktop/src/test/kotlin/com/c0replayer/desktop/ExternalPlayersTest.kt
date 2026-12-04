package com.c0replayer.desktop

import com.c0replayer.desktop.external.ExternalPlayer
import com.c0replayer.desktop.external.ExternalPlayerCommand
import com.c0replayer.desktop.external.ExternalPlayerDetector
import com.c0replayer.desktop.external.ExternalPlayerKind
import com.c0replayer.desktop.external.ExternalPlayerSystem
import com.c0replayer.desktop.external.ProbeProcessResult
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test

class ExternalPlayersTest {
    private class FakeSystem(
        override val isWindows: Boolean,
        val files: Set<String> = emptySet(),
        val env: Map<String, String> = emptyMap(),
        val results: Map<List<String>, ProbeProcessResult> = emptyMap(),
    ) : ExternalPlayerSystem {
        val ran = mutableListOf<List<String>>()
        override fun env(name: String): String? = env[name]
        override fun isExecutableFile(path: String): Boolean = path in files
        override fun run(command: List<String>, timeoutMs: Long): ProbeProcessResult? {
            ran += command
            return results[command]
        }
        override fun start(command: List<String>) = Unit
    }

    @Test
    fun linuxDetectsPathFlatpakAndSnap() {
        val fake = FakeSystem(
            isWindows = false,
            files = setOf("/usr/bin/vlc", "/usr/bin/flatpak", "/snap/bin/mpv"),
            env = mapOf("PATH" to "/usr/local/bin:/usr/bin"),
            results = mapOf(
                listOf("/usr/bin/flatpak", "info", "io.mpv.Mpv") to ProbeProcessResult(0, "ok"),
                listOf("/usr/bin/flatpak", "info", "org.videolan.VLC") to ProbeProcessResult(1, ""),
            ),
        )
        val found = ExternalPlayerDetector.detect(fake)
        assertEquals(
            listOf("vlc:/usr/bin/vlc", "flatpak:io.mpv.Mpv", "mpv:/snap/bin/mpv"),
            found.map { it.id },
        )
        val flat = found.first { it.id.startsWith("flatpak:") }
        assertEquals(listOf("run", "io.mpv.Mpv"), flat.prefixArgs)
    }

    @Test
    fun linuxWithoutFlatpakRunsNoProcess() {
        val fake = FakeSystem(isWindows = false, env = mapOf("PATH" to "/usr/bin"))
        assertTrue(ExternalPlayerDetector.detect(fake).isEmpty())
        assertTrue(fake.ran.isEmpty())
    }

    @Test
    fun windowsDetectsKnownPathsAndRegistry() {
        val fake = FakeSystem(
            isWindows = true,
            files = setOf(
                "C:\\Program Files\\VideoLAN\\VLC\\vlc.exe",
                "C:\\Program Files (x86)\\MPC-HC\\mpc-hc.exe",
                "D:\\Apps\\VLC\\vlc.exe",
            ),
            env = mapOf("ProgramFiles" to "C:\\Program Files", "ProgramFiles(x86)" to "C:\\Program Files (x86)", "PATH" to "C:\\Windows"),
            results = mapOf(
                listOf("reg", "query", "HKLM\\SOFTWARE\\VideoLAN\\VLC", "/v", "InstallDir") to
                    ProbeProcessResult(0, "\r\nHKEY_LOCAL_MACHINE\\SOFTWARE\\VideoLAN\\VLC\r\n    InstallDir    REG_SZ    D:\\Apps\\VLC\r\n"),
            ),
        )
        val found = ExternalPlayerDetector.detect(fake)
        assertEquals(
            listOf(
                "C:\\Program Files\\VideoLAN\\VLC\\vlc.exe",
                "C:\\Program Files (x86)\\MPC-HC\\mpc-hc.exe",
                "D:\\Apps\\VLC\\vlc.exe",
            ),
            found.map { it.executable },
        )
        assertEquals(ExternalPlayerKind.MPC_HC, found[1].kind)
    }

    @Test
    fun registryFailureIsIgnored() {
        val fake = FakeSystem(isWindows = true, env = mapOf("ProgramFiles" to "C:\\Program Files"))
        assertTrue(ExternalPlayerDetector.detect(fake).isEmpty())
    }

    private val vlc = ExternalPlayer("vlc:/usr/bin/vlc", "VLC", "/usr/bin/vlc", ExternalPlayerKind.VLC)

    @Test
    fun commandKeepsUrlAsOwnArgument() {
        val url = "https://host.example/a.m3u8?x=1&y=2"
        val cmd = ExternalPlayerCommand.build(vlc, url).getOrThrow()
        assertEquals(listOf("/usr/bin/vlc", url), cmd)
    }

    @Test
    fun commandRejectsInjectionAndBadSchemes() {
        assertTrue(ExternalPlayerCommand.build(vlc, "--fullscreen").isFailure)
        assertTrue(ExternalPlayerCommand.build(vlc, "-h").isFailure)
        assertTrue(ExternalPlayerCommand.build(vlc, "ftp://host.example/a").isFailure)
        assertTrue(ExternalPlayerCommand.build(vlc, "http://host.example/a --extra").isFailure)
        assertTrue(ExternalPlayerCommand.build(vlc.copy(executable = "-evil"), "http://host.example/a").isFailure)
    }

    @Test
    fun headersOnlyForVlcAndMpv() {
        val headers = mapOf("user-agent" to "UA/1", "Referer" to "https://ref.example/")
        assertEquals(
            listOf("--http-user-agent=UA/1", "--http-referrer=https://ref.example/"),
            ExternalPlayerCommand.headerArgs(ExternalPlayerKind.VLC, headers),
        )
        assertEquals(
            listOf("--user-agent=UA/1", "--referrer=https://ref.example/"),
            ExternalPlayerCommand.headerArgs(ExternalPlayerKind.MPV, headers),
        )
        assertTrue(ExternalPlayerCommand.headerArgs(ExternalPlayerKind.POTPLAYER, headers).isEmpty())
        assertTrue(ExternalPlayerCommand.headerArgs(ExternalPlayerKind.VLC, mapOf("User-Agent" to "a\nb")).isEmpty())
    }

    @Test
    fun flatpakCommandUsesPrefixArgs() {
        val p = ExternalPlayer("flatpak:org.videolan.VLC", "VLC", "/usr/bin/flatpak", ExternalPlayerKind.VLC, listOf("run", "org.videolan.VLC"))
        assertEquals(
            listOf("/usr/bin/flatpak", "run", "org.videolan.VLC", "http://h.example/a"),
            ExternalPlayerCommand.build(p, "http://h.example/a").getOrThrow(),
        )
    }

    @Test
    fun customPlayerOnlyExecutables() {
        val fake = FakeSystem(isWindows = false, files = setOf("/opt/p/play"))
        assertNotNull(ExternalPlayerCommand.customPlayer("/opt/p/play", fake))
        assertNull(ExternalPlayerCommand.customPlayer("/opt/p/missing", fake))
        assertNull(ExternalPlayerCommand.customPlayer("-x", fake))
        assertNull(ExternalPlayerCommand.customPlayer("  ", fake))
        val win = FakeSystem(isWindows = true, files = setOf("C:\\p\\a.txt", "C:\\p\\a.exe"))
        assertNull(ExternalPlayerCommand.customPlayer("C:\\p\\a.txt", win))
        assertNotNull(ExternalPlayerCommand.customPlayer("C:\\p\\a.exe", win))
    }
}
