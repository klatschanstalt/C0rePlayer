package com.c0replayer.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import com.c0replayer.core.datastore.SecureData
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.datastore.crypto.AesGcmCipher
import com.c0replayer.core.datastore.crypto.EncryptedJsonSerializer
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import kotlinx.coroutines.CoroutineScope

/** Verschlüsselte Test-DataStores in temporären Dateien (Software-Schlüssel statt Android Keystore). */
object DataTestSupport {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val cipher = AesGcmCipher { key }

    private fun tempFile(name: String): File = Files.createTempDirectory("c0re-data").toFile().resolve(name)

    fun secureStore(scope: CoroutineScope): DataStore<SecureData> = DataStoreFactory.create(
        serializer = EncryptedJsonSerializer(cipher, SecureData.serializer(), SecureData()),
        scope = scope,
        produceFile = { tempFile("secure.enc") },
    )

    fun preferencesStore(scope: CoroutineScope): DataStore<UserPreferences> = DataStoreFactory.create(
        serializer = EncryptedJsonSerializer(cipher, UserPreferences.serializer(), UserPreferences()),
        scope = scope,
        produceFile = { tempFile("prefs.enc") },
    )
}
