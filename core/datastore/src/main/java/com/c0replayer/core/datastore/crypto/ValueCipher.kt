package com.c0replayer.core.datastore.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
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

/** Schlüssel liegt nicht exportierbar im Android Keystore (TEE/StrongBox, sofern verfügbar). */
class KeystoreValueCipher(alias: String = DEFAULT_ALIAS) : AesGcmCipher({ getOrCreateKey(alias) }) {
    companion object {
        const val DEFAULT_ALIAS = "c0replayer_datastore_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"

        @Synchronized
        private fun getOrCreateKey(alias: String): SecretKey {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            generator.init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            return generator.generateKey()
        }
    }
}
