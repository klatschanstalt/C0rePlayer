package com.c0replayer.core.data.backup

import android.content.Context
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.model.SourceCredentials
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Snapshot-Datei im privaten App-Speicher, AES-GCM-verschluesselt ([BackupCrypto]) mit einem zufaelligen Schluessel,
 * der im verschluesselten [SecureStorage] liegt (reservierte Quell-ID [KEY_SLOT], nie eine echte Quelle).
 */
@Singleton
class FileRestoreSnapshotStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val secureStorage: SecureStorage,
) : RestoreSnapshotStore {
    private val file get() = File(context.filesDir, FILE_NAME)

    override suspend fun save(bytes: ByteArray) {
        val key = newKey()
        // Schluessel zuerst: ohne Schluessel waere eine vorhandene Datei unlesbar.
        secureStorage.setCredentials(KEY_SLOT, SourceCredentials(password = String(key)))
        val encrypted = BackupCrypto.encrypt(bytes, key)
        withContext(Dispatchers.IO) {
            val tmp = File(context.filesDir, "$FILE_NAME.tmp")
            tmp.writeBytes(encrypted)
            if (!tmp.renameTo(file)) {
                file.delete()
                check(tmp.renameTo(file)) { "snapshot not persisted" }
            }
        }
    }

    override suspend fun load(): ByteArray? {
        val key = secureStorage.credentials(KEY_SLOT)?.password?.toCharArray() ?: return null
        val data = withContext(Dispatchers.IO) { file.takeIf { it.isFile }?.readBytes() } ?: return null
        return try {
            BackupCrypto.decrypt(data, key)
        } catch (_: BackupException) {
            null
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            file.delete()
            File(context.filesDir, "$FILE_NAME.tmp").delete()
        }
        secureStorage.setCredentials(KEY_SLOT, null)
    }

    private fun newKey(): CharArray {
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
        return Base64.getEncoder().encodeToString(raw).toCharArray()
    }

    private companion object {
        const val FILE_NAME = "restore-snapshot.bin"
        const val KEY_SLOT = -1L
    }
}
