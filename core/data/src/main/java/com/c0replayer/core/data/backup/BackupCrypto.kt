package com.c0replayer.core.data.backup

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Fehler beim Lesen einer Backup-Datei. */
sealed class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** Keine C0rePlayer-Backup-Datei (Magic/Länge/Parameter ungültig oder Inhalt nicht lesbar). */
    class InvalidFormat(message: String, cause: Throwable? = null) : BackupException(message, cause)

    /** Backup stammt aus einer neueren, unbekannten Dateiversion. */
    class UnsupportedVersion(val version: Int) : BackupException("Unsupported backup version $version")

    /** GCM-Tag stimmt nicht: falsches Passwort ODER veränderte/beschädigte Datei (nicht unterscheidbar). */
    class WrongPasswordOrCorrupt(cause: Throwable? = null) : BackupException("Wrong password or corrupted backup", cause)
}

/**
 * Dateiformat: `MAGIC(4) | VERSION(1) | ITERATIONS(4, big endian) | SALT(16) | IV(12) | AES-256-GCM(Ciphertext+Tag)`.
 * Schlüssel: PBKDF2-HmacSHA256 aus dem Nutzerpasswort (zufälliges Salt je Datei). Der gesamte Header wird als
 * AAD authentifiziert, sodass auch Header-Manipulation (z. B. Iterationen herabsetzen) auffällt.
 */
object BackupCrypto {
    private val MAGIC = byteArrayOf('C'.code.toByte(), '0'.code.toByte(), 'R'.code.toByte(), 'B'.code.toByte())
    const val VERSION = 1
    const val ITERATIONS = 210_000
    private const val MAX_ITERATIONS = 5_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val HEADER_BYTES = 4 + 1 + 4 + SALT_BYTES + IV_BYTES

    fun encrypt(plain: ByteArray, password: CharArray, random: SecureRandom = SecureRandom()): ByteArray {
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val header = ByteBuffer.allocate(HEADER_BYTES)
            .put(MAGIC).put(VERSION.toByte()).putInt(ITERATIONS).put(salt).put(iv)
            .array()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt, ITERATIONS), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(header)
        return header + cipher.doFinal(plain)
    }

    /** @throws BackupException bei ungültigem Format, unbekannter Version, falschem Passwort oder Manipulation. */
    fun decrypt(file: ByteArray, password: CharArray): ByteArray {
        // Mindestens Header + GCM-Tag.
        if (file.size < HEADER_BYTES + TAG_BITS / 8) throw BackupException.InvalidFormat("File too short")
        val buf = ByteBuffer.wrap(file)
        val magic = ByteArray(MAGIC.size).also { buf.get(it) }
        if (!magic.contentEquals(MAGIC)) throw BackupException.InvalidFormat("Bad magic")
        val version = buf.get().toInt() and 0xFF
        if (version != VERSION) throw BackupException.UnsupportedVersion(version)
        val iterations = buf.getInt()
        // Untergrenze verhindert Downgrade auf billige Schlüsselableitung, Obergrenze eine DoS-Datei.
        if (iterations < ITERATIONS || iterations > MAX_ITERATIONS) throw BackupException.InvalidFormat("Bad iteration count")
        val salt = ByteArray(SALT_BYTES).also { buf.get(it) }
        val iv = ByteArray(IV_BYTES).also { buf.get(it) }
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(file, 0, HEADER_BYTES)
            return cipher.doFinal(file, HEADER_BYTES, file.size - HEADER_BYTES)
        } catch (e: GeneralSecurityException) {
            throw BackupException.WrongPasswordOrCorrupt(e)
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
