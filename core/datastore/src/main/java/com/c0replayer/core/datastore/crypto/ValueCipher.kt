package com.c0replayer.core.datastore.crypto

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface ValueCipher {
    fun encrypt(plain: ByteArray): ByteArray
    @Throws(GeneralSecurityException::class)
    fun decrypt(encrypted: ByteArray): ByteArray
}

/**
 * AES-256-GCM. Format: [1 Byte Version][12 Byte IV][Ciphertext+Tag].
 * Der Schlüssel wird über [keyProvider] bezogen (Android Keystore in Produktion, Software-Key in Tests).
 */
open class AesGcmCipher(private val keyProvider: () -> SecretKey) : ValueCipher {
    override fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        val iv = cipher.iv
        val body = cipher.doFinal(plain)
        return ByteBuffer.allocate(1 + iv.size + body.size).put(VERSION).put(iv).put(body).array()
    }

    override fun decrypt(encrypted: ByteArray): ByteArray {
        if (encrypted.size < 1 + IV_LENGTH || encrypted[0] != VERSION) {
            throw GeneralSecurityException("Unbekanntes Format")
        }
        val iv = encrypted.copyOfRange(1, 1 + IV_LENGTH)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(encrypted, 1 + IV_LENGTH, encrypted.size - 1 - IV_LENGTH)
    }

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val VERSION: Byte = 1
        private const val IV_LENGTH = 12
        private const val TAG_BITS = 128
    }
}
