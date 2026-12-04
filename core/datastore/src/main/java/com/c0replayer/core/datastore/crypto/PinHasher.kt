package com.c0replayer.core.datastore.crypto

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.serialization.Serializable

@Serializable
data class PinHash(val salt: String, val hash: String, val iterations: Int) {
    override fun toString(): String = "PinHash(***)"
}

/** PBKDF2-HMAC-SHA256 mit zufälligem Salt; der Klartext-PIN wird nie gespeichert. */
class PinHasher(private val iterations: Int = DEFAULT_ITERATIONS) {
    private val random = SecureRandom()

    fun hash(pin: String): PinHash {
        require(isValidPin(pin)) { "PIN muss aus 4 bis 8 Ziffern bestehen" }
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        return PinHash(encoder.encodeToString(salt), encoder.encodeToString(derive(pin, salt, iterations)), iterations)
    }

    fun verify(pin: String, stored: PinHash): Boolean {
        if (!isValidPin(pin)) return false
        val expected = decoder.decode(stored.hash)
        val actual = derive(pin, decoder.decode(stored.salt), stored.iterations)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun derive(pin: String, salt: ByteArray, rounds: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, rounds, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        const val DEFAULT_ITERATIONS = 120_000
        private const val SALT_BYTES = 16
        private const val KEY_BITS = 256
        private val encoder = Base64.getEncoder()
        private val decoder = Base64.getDecoder()

        fun isValidPin(pin: String): Boolean = pin.length in 4..8 && pin.all { it in '0'..'9' }
    }
}
