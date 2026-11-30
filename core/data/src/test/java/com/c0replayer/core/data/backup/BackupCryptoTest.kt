package com.c0replayer.core.data.backup

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCryptoTest {
    private val password = "correct horse battery".toCharArray()
    private val plain = """{"hello":"welt"}""".encodeToByteArray()

    @Test
    fun roundTrip_restoresPlaintext_andIsRandomized() {
        val a = BackupCrypto.encrypt(plain, password)
        val b = BackupCrypto.encrypt(plain, password)
        assertThat(a).isNotEqualTo(b) // Salt und IV sind zufällig
        assertThat(BackupCrypto.decrypt(a, password)).isEqualTo(plain)
        assertThat(a.decodeToString()).doesNotContain("welt")
        assertThat(a.copyOfRange(0, 4).decodeToString()).isEqualTo("C0RB")
    }

    @Test
    fun wrongPassword_isRejected() {
        val file = BackupCrypto.encrypt(plain, password)
        assertThrows(BackupException.WrongPasswordOrCorrupt::class.java) { BackupCrypto.decrypt(file, "falsch".toCharArray()) }
    }

    @Test
    fun tamperedCiphertextOrTag_isRejected() {
        val file = BackupCrypto.encrypt(plain, password)
        val body = file.copyOf().also { it[HEADER] = (it[HEADER] + 1).toByte() }
        val tag = file.copyOf().also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() }
        assertThrows(BackupException.WrongPasswordOrCorrupt::class.java) { BackupCrypto.decrypt(body, password) }
        assertThrows(BackupException.WrongPasswordOrCorrupt::class.java) { BackupCrypto.decrypt(tag, password) }
    }

    @Test
    fun tamperedSaltOrIv_isRejected() {
        val file = BackupCrypto.encrypt(plain, password)
        val salt = file.copyOf().also { it[9] = (it[9] + 1).toByte() }
        val iv = file.copyOf().also { it[HEADER - 1] = (it[HEADER - 1] + 1).toByte() }
        assertThrows(BackupException.WrongPasswordOrCorrupt::class.java) { BackupCrypto.decrypt(salt, password) }
        assertThrows(BackupException.WrongPasswordOrCorrupt::class.java) { BackupCrypto.decrypt(iv, password) }
    }

    @Test
    fun invalidHeaders_areRejected() {
        val file = BackupCrypto.encrypt(plain, password)
        assertThrows(BackupException.InvalidFormat::class.java) { BackupCrypto.decrypt(ByteArray(10), password) }
        val magic = file.copyOf().also { it[0] = 'X'.code.toByte() }
        assertThrows(BackupException.InvalidFormat::class.java) { BackupCrypto.decrypt(magic, password) }
        val version = file.copyOf().also { it[4] = 9 }
        assertThrows(BackupException.UnsupportedVersion::class.java) { BackupCrypto.decrypt(version, password) }
        // Iterationen herabgesetzt (Downgrade-Versuch): wird vor der Schlüsselableitung abgelehnt.
        val weak = file.copyOf().also { it[5] = 0; it[6] = 0; it[7] = 0; it[8] = 1 }
        assertThrows(BackupException.InvalidFormat::class.java) { BackupCrypto.decrypt(weak, password) }
    }

    @Test
    fun iterationCount_meetsMinimum() {
        assertThat(BackupCrypto.ITERATIONS).isAtLeast(210_000)
        val file = BackupCrypto.encrypt(plain, password)
        val stored = java.nio.ByteBuffer.wrap(file, 5, 4).getInt()
        assertThat(stored).isEqualTo(BackupCrypto.ITERATIONS)
    }

    private companion object {
        const val HEADER = 4 + 1 + 4 + 16 + 12
    }
}
