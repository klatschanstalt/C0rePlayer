package com.c0replayer.core.datastore.crypto

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** DataStore-Serializer, der den gesamten Inhalt als JSON serialisiert und mit [cipher] verschlüsselt. */
class EncryptedJsonSerializer<T>(
    private val cipher: ValueCipher,
    private val serializer: KSerializer<T>,
    override val defaultValue: T,
) : Serializer<T> {

    override suspend fun readFrom(input: InputStream): T {
        val bytes = input.readBytes()
        if (bytes.isEmpty()) return defaultValue
        return try {
            json.decodeFromString(serializer, cipher.decrypt(bytes).decodeToString())
        } catch (e: GeneralSecurityException) {
            throw CorruptionException("Entschlüsselung fehlgeschlagen", e)
        } catch (e: SerializationException) {
            throw CorruptionException("Ungültige Daten", e)
        } catch (e: IllegalArgumentException) {
            throw CorruptionException("Ungültige Daten", e)
        }
    }

    override suspend fun writeTo(t: T, output: OutputStream) {
        output.write(cipher.encrypt(json.encodeToString(serializer, t).encodeToByteArray()))
    }

    companion object {
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
            explicitNulls = false
        }
    }
}
