package com.c0replayer.core.datastore.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.c0replayer.core.datastore.AndroidBootClock
import com.c0replayer.core.datastore.BootClock
import com.c0replayer.core.datastore.SecureData
import com.c0replayer.core.datastore.UserPreferences
import com.c0replayer.core.datastore.crypto.EncryptedJsonSerializer
import com.c0replayer.core.datastore.crypto.KeystoreValueCipher
import com.c0replayer.core.datastore.crypto.PinHasher
import com.c0replayer.core.datastore.crypto.ValueCipher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides
    @Singleton
    fun providesCipher(): ValueCipher = KeystoreValueCipher()

    @Provides
    @Singleton
    fun providesBootClock(@ApplicationContext context: Context): BootClock = AndroidBootClock(context)

    @Provides
    @Singleton
    fun providesPinHasher(): PinHasher = PinHasher()

    /**
     * Ist der Keystore-Schlüssel nicht mehr vorhanden (z. B. nach Geräte-Restore), kann die Datei nicht
     * entschlüsselt werden – sie wird dann durch Standardwerte ersetzt, statt die App abstürzen zu lassen.
     */
    @Provides
    @Singleton
    fun providesSecureStore(@ApplicationContext context: Context, cipher: ValueCipher): DataStore<SecureData> =
        DataStoreFactory.create(
            serializer = EncryptedJsonSerializer(cipher, SecureData.serializer(), SecureData()),
            corruptionHandler = ReplaceFileCorruptionHandler { SecureData() },
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            produceFile = { context.dataStoreFile("secure.enc") },
        )

    @Provides
    @Singleton
    fun providesUserPreferences(@ApplicationContext context: Context, cipher: ValueCipher): DataStore<UserPreferences> =
        DataStoreFactory.create(
            serializer = EncryptedJsonSerializer(cipher, UserPreferences.serializer(), UserPreferences()),
            corruptionHandler = ReplaceFileCorruptionHandler { UserPreferences() },
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            produceFile = { context.dataStoreFile("preferences.enc") },
        )
}
