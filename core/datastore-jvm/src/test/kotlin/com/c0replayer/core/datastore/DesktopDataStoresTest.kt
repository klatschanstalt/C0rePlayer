package com.c0replayer.core.datastore

import com.c0replayer.core.datastore.crypto.ProtectedKeyCipher
import com.c0replayer.core.model.SourceCredentials
import com.google.common.truth.Truth.assertThat
import java.nio.file.Files
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test

class DesktopDataStoresTest {
    @Test
    fun protectedKey_isStableAndNotPlainOnWindows() {
        val dir = Files.createTempDirectory("c0re-key").toFile()
        try {
            val keyFile = dir.resolve("key.bin")
            val encrypted = ProtectedKeyCipher(keyFile).encrypt("geheim".toByteArray())
            assertThat(keyFile.isFile).isTrue()
            // Neue Instanz liest denselben Schlüssel aus der Datei.
            assertThat(ProtectedKeyCipher(keyFile).decrypt(encrypted).decodeToString()).isEqualTo("geheim")
            if (System.getProperty("os.name").startsWith("Windows")) {
                assertThat(keyFile.length()).isGreaterThan(32L) // DPAPI-Blob statt Rohschlüssel
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun secureStore_persistsCredentialsEncrypted() = runBlocking<Unit> {
        val dir = Files.createTempDirectory("c0re-ds").toFile()
        try {
            val stores = DesktopDataStores(dir)
            stores.secure.updateData { it.copy(credentials = it.credentials + (1L to SourceCredentials(password = "pw-123"))) }
            assertThat(stores.secure.data.first().credentials[1L]?.password).isEqualTo("pw-123")
            val onDisk = dir.resolve("secure.enc").readBytes().decodeToString()
            assertThat(onDisk).doesNotContain("pw-123")
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun bootClock_isMonotonic() {
        val a = DesktopBootClock.elapsedRealtimeMs()
        val b = DesktopBootClock.elapsedRealtimeMs()
        assertThat(b).isAtLeast(a)
        assertThat(DesktopBootClock.bootCount()).isEqualTo(BootClock.UNKNOWN_BOOT_COUNT)
    }
}
