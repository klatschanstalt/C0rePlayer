package com.c0replayer.desktop

import com.c0replayer.core.datastore.crypto.PinHash
import com.c0replayer.core.model.SourceConfig
import com.c0replayer.core.model.SourceCredentials
import com.c0replayer.core.model.SourceType
import com.c0replayer.desktop.app.AppGraph
import com.c0replayer.desktop.app.DesktopBackup
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Verschlüsseltes Backup (C0RB) der Desktop-App: Export auf einem Rechner, Import auf einem frischen. */
class DesktopBackupTest {
    @Test
    fun exportAndRestoreOnFreshInstall() = runBlocking {
        val a = Files.createTempDirectory("c0re-bk-a").toFile()
        val b = Files.createTempDirectory("c0re-bk-b").toFile()
        val source = AppGraph(a)
        val bytes = try {
            val id = source.sourceSecrets.add(SourceConfig(name = "Xtream", type = SourceType.XTREAM, url = "http://example.invalid:8080", username = "user"))
            source.secureStorage.setCredentials(id, SourceCredentials(password = "geheim-123"))
            source.secureStorage.setParentalPinHash(PinHash("salt-pin", "hash-pin", 1000))
            source.secureStorage.setOpenSubtitles("os-key", "os-user", "os-pass")
            DesktopBackup.create(source).export("backup-pass".toCharArray())
        } finally {
            source.close()
        }
        assertTrue(!bytes.decodeToString().contains("geheim-123"), "password must not appear in clear text")
        assertTrue(!bytes.decodeToString().contains("hash-pin"), "PIN hash must not appear in clear text")

        val target = AppGraph(b)
        try {
            val manager = DesktopBackup.create(target)
            val payload = manager.decode(bytes, "backup-pass".toCharArray())
            manager.restore(payload, resyncSources = false)
            val restored = target.sources.allOnce()
            assertEquals(listOf("Xtream"), restored.map { it.name })
            assertEquals("geheim-123", target.secureStorage.credentials(restored.single().id)?.password)
            assertEquals(PinHash("salt-pin", "hash-pin", 1000), target.secureStorage.parentalPinHash())
            assertEquals("os-pass", target.secureStorage.openSubtitlesConfig().third)
            val wrong = runCatching { manager.decode(bytes, "falsch".toCharArray()) }
            assertTrue(wrong.isFailure, "wrong password must fail")
        } finally {
            target.close()
            a.deleteRecursively()
            b.deleteRecursively()
        }
    }
}
