package com.c0replayer.core.datastore.crypto

import com.sun.jna.Platform
import com.sun.jna.platform.win32.Crypt32Util
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Desktop-Gegenstück zum Android-Keystore: zufälliger AES-256-Schlüssel in [keyFile]. Unter Windows wird er
 * mit DPAPI an das Benutzerkonto gebunden (CryptProtectData), sodass die Datei auf anderen Konten oder
 * Rechnern unbrauchbar ist; sonst Datei mit Rechten nur für den Besitzer (Entwicklung unter Linux/macOS).
 * Ist der Schlüssel unlesbar, ersetzen die DataStores ihre Daten durch Standardwerte (wie auf Android).
 */
class ProtectedKeyCipher(keyFile: File) : AesGcmCipher({ loadOrCreateKey(keyFile) }) {
    companion object {
        private const val KEY_BYTES = 32
        private val cache = HashMap<String, SecretKey>()

        @Synchronized
        private fun loadOrCreateKey(file: File): SecretKey = cache.getOrPut(file.absolutePath) {
            val raw = if (file.isFile) unprotect(file.readBytes()) else createKey(file)
            SecretKeySpec(raw, "AES")
        }

        private fun createKey(file: File): ByteArray {
            val raw = ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes)
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeBytes(protect(raw))
            restrictToOwner(tmp)
            check(tmp.renameTo(file) || (file.delete() && tmp.renameTo(file))) { "cannot store key" }
            return raw
        }

        private fun protect(raw: ByteArray): ByteArray = if (Platform.isWindows()) Crypt32Util.cryptProtectData(raw) else raw

        private fun unprotect(stored: ByteArray): ByteArray =
            if (Platform.isWindows()) Crypt32Util.cryptUnprotectData(stored) else stored

        private fun restrictToOwner(file: File) {
            if (Platform.isWindows()) return
            runCatching { Files.setPosixFilePermissions(file.toPath(), PosixFilePermissions.fromString("rw-------")) }
        }
    }
}
