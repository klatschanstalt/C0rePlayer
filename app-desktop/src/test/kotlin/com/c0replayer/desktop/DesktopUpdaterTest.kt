package com.c0replayer.desktop

import com.c0replayer.desktop.app.PackageDetector
import com.c0replayer.desktop.app.PackageKind
import com.c0replayer.desktop.app.SystemProbe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopUpdaterTest {
    private class FakeProbe(
        override val isWindows: Boolean = false,
        val env: Map<String, String> = emptyMap(),
        val files: Set<String> = emptySet(),
        val entries: Set<Pair<String, String>> = emptySet(),
        val commandsOk: Set<String> = emptySet(),
        val texts: Map<String, String> = emptyMap(),
        val program: String? = null,
    ) : SystemProbe {
        override fun env(name: String) = env[name]
        override fun exists(path: String) = path in files
        override fun hasEntry(dir: String, prefix: String) = (dir to prefix) in entries
        override fun commandSucceeds(vararg command: String) = command.joinToString(" ") in commandsOk
        override fun readText(path: String) = texts[path]
        override fun programPath() = program
    }

    @Test fun windowsMsiByPath() {
        val p = FakeProbe(true, mapOf("LOCALAPPDATA" to "C:\\Users\\a\\AppData\\Local"),
            program = "C:\\Users\\a\\AppData\\Local\\Programs\\C0rePlayer\\C0rePlayer.exe")
        assertEquals(PackageKind.WINDOWS_MSI, PackageDetector.detect(p))
    }

    @Test fun windowsMsiByRegistry() {
        val p = FakeProbe(true, commandsOk = setOf("reg query HKCU\\Software\\klatschanstalt\\C0rePlayer"))
        assertEquals(PackageKind.WINDOWS_MSI, PackageDetector.detect(p))
    }

    @Test fun windowsPortable() {
        assertEquals(PackageKind.WINDOWS_PORTABLE, PackageDetector.detect(FakeProbe(true, program = "D:\\x\\C0rePlayer.exe")))
    }

    @Test fun linuxDeb() {
        val p = FakeProbe(files = setOf("/var/lib/dpkg/info/c0replayer.list"))
        assertEquals(PackageKind.LINUX_DEB, PackageDetector.detect(p))
    }

    @Test fun linuxArch() {
        assertEquals(PackageKind.LINUX_ARCH, PackageDetector.detect(FakeProbe(commandsOk = setOf("pacman -Qq c0replayer-bin"))))
        val p = FakeProbe(entries = setOf("/var/lib/pacman/local" to "c0replayer-bin-"))
        assertEquals(PackageKind.LINUX_ARCH, PackageDetector.detect(p))
    }

    @Test fun linuxUnknown() {
        assertEquals(PackageKind.UNKNOWN, PackageDetector.detect(FakeProbe()))
    }

    @Test fun signedRepo() {
        assertTrue(PackageDetector.hasSignedRepo(FakeProbe(files = setOf("/etc/apt/sources.list.d/c0replayer.sources"))))
        assertTrue(PackageDetector.hasSignedRepo(FakeProbe(texts = mapOf("/etc/pacman.conf" to "[options]\n[c0replayer]\nServer=x"))))
        assertFalse(PackageDetector.hasSignedRepo(FakeProbe(texts = mapOf("/etc/pacman.conf" to "[options]"))))
        assertFalse(PackageDetector.hasSignedRepo(FakeProbe(isWindows = true, files = setOf("/etc/apt/sources.list.d/c0replayer.sources"))))
    }
}

class UpdateApiPropertyTest {
    private fun base(v: String?) = com.c0replayer.core.network.update.UpdateChecker.localApiBaseOrNull(v)

    @Test fun onlyLocalhostAllowed() {
        assertEquals("http://127.0.0.1:8080", base("http://127.0.0.1:8080/"))
        assertEquals("http://localhost:1", base("http://localhost:1"))
        assertEquals(null, base("http://example.com"))
        assertEquals(null, base("https://api.github.com"))
        assertEquals(null, base("http://127.0.0.1.evil.com"))
        assertEquals(null, base(""))
        assertEquals(null, base(null))
    }
}
