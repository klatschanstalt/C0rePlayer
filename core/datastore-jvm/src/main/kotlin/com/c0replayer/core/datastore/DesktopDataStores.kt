package com.c0replayer.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.c0replayer.core.datastore.crypto.EncryptedJsonSerializer
import com.c0replayer.core.datastore.crypto.ProtectedKeyCipher
import com.c0replayer.core.datastore.crypto.ValueCipher
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Verschlüsselte DataStores der Desktop-App (gleiche Dateien und Formate wie auf Android). Eine Instanz pro
 * Prozess erzeugen – DataStore erlaubt je Datei nur einen aktiven Store.
 */
class DesktopDataStores(dir: File, val cipher: ValueCipher = ProtectedKeyCipher(File(dir, "key.bin"))) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    val secure: DataStore<SecureData> = DataStoreFactory.create(
        serializer = EncryptedJsonSerializer(cipher, SecureData.serializer(), SecureData()),
        corruptionHandler = ReplaceFileCorruptionHandler { SecureData() },
        scope = scope,
        produceFile = { File(dir, "secure.enc") },
    )

    val preferences: DataStore<UserPreferences> = DataStoreFactory.create(
        serializer = EncryptedJsonSerializer(cipher, UserPreferences.serializer(), UserPreferences()),
        corruptionHandler = ReplaceFileCorruptionHandler { UserPreferences() },
        scope = scope,
        produceFile = { File(dir, "preferences.enc") },
    )
}
