package com.c0replayer.core.datastore

import androidx.datastore.core.DataStoreFactory
import com.c0replayer.core.datastore.crypto.AesGcmCipher
import com.c0replayer.core.datastore.crypto.EncryptedJsonSerializer
import com.c0replayer.core.datastore.crypto.PinHasher
import com.c0replayer.core.model.SourceCredentials
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test

class DataStoreTest {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val cipher = AesGcmCipher { key }

    private fun TestScope.secureStore(file: File) = DataStoreFactory.create(
        serializer = EncryptedJsonSerializer(cipher, SecureData.serializer(), SecureData()),
        scope = backgroundScope,
        produceFile = { file },
    )

    private fun tempFile(): File = Files.createTempDirectory("c0re").toFile().resolve("secure.enc")

    @Test
    fun cipher_roundTripsAndDetectsTampering() {
        val encrypted = cipher.encrypt("geheim".toByteArray())
        assertThat(cipher.decrypt(encrypted).decodeToString()).isEqualTo("geheim")
        assertThat(cipher.encrypt("geheim".toByteArray())).isNotEqualTo(encrypted) // zufälliger IV
        encrypted[encrypted.size - 1] = (encrypted.last() + 1).toByte()
        val failure = runCatching { cipher.decrypt(encrypted) }
        assertThat(failure.isFailure).isTrue()
    }

    @Test
    fun credentials_areEncryptedOnDisk() = runTest {
        val file = tempFile()
        val storage = SecureStorage(secureStore(file))
        storage.setCredentials(1L, SourceCredentials(password = "SuperSecret123"))
        storage.setOpenSubtitles(apiKey = " user-key ")

        assertThat(storage.credentials(1L)?.password).isEqualTo("SuperSecret123")
        assertThat(storage.openSubtitlesApiKey.first()).isEqualTo("user-key")
        val raw = file.readBytes().decodeToString()
        assertThat(raw).doesNotContain("SuperSecret123")
        assertThat(raw).doesNotContain("user-key")

        storage.setCredentials(1L, null)
        assertThat(storage.credentials(1L)).isNull()
    }

    @Test
    fun pinHasher_verifiesAndRejectsInvalidPins() {
        val hasher = PinHasher(iterations = 1_000)
        val hash = hasher.hash("1234")
        assertThat(hasher.verify("1234", hash)).isTrue()
        assertThat(hasher.verify("4321", hash)).isFalse()
        assertThat(hash.hash).doesNotContain("1234")
        assertThat(PinHasher.isValidPin("12a4")).isFalse()
        assertThat(PinHasher.isValidPin("123")).isFalse()
    }

    @Test
    fun parentalControl_locksOutAfterFiveFailures() = runTest {
        var now = 1_000_000L
        val control = ParentalControl(secureStore(tempFile()), PinHasher(iterations = 1_000)) { now }
        assertThat(control.verify("0000")).isEqualTo(PinCheck.NoPinSet)
        assertThat(control.setPin("2468")).isEqualTo(PinCheck.Success)
        assertThat(control.isPinSet.first()).isTrue()

        repeat(4) { assertThat(control.verify("1111")).isInstanceOf(PinCheck.Wrong::class.java) }
        val locked = control.verify("1111")
        assertThat(locked).isEqualTo(PinCheck.LockedOut(now + ParentalControl.BASE_LOCK_MS))
        assertThat(control.verify("2468")).isInstanceOf(PinCheck.LockedOut::class.java)

        now += ParentalControl.BASE_LOCK_MS + 1
        assertThat(control.verify("2468")).isEqualTo(PinCheck.Success)
        assertThat(control.setPin("1357", currentPin = "0000")).isInstanceOf(PinCheck.Wrong::class.java)
        assertThat(control.setPin("1357", currentPin = "2468")).isEqualTo(PinCheck.Success)
        assertThat(control.clearPin("1357")).isEqualTo(PinCheck.Success)
        assertThat(control.isPinSet.first()).isFalse()
    }

    @Test
    fun userPreferences_clampAudioDelayAndKeepSearchHistory() = runTest {
        val store = DataStoreFactory.create(
            serializer = EncryptedJsonSerializer(cipher, UserPreferences.serializer(), UserPreferences()),
            scope = backgroundScope,
            produceFile = { tempFile() },
        )
        val repo = UserPreferencesRepository(store)
        repo.setAudioDelay(5_000)
        assertThat(repo.playerSettings.first().audioDelayMs).isEqualTo(2_000)
        repo.setAudioDelay(-150)
        assertThat(repo.playerSettings.first().audioDelayMs).isEqualTo(-150)
        repo.addSearchQuery("Tatort")
        repo.addSearchQuery("tatort")
        repo.addSearchQuery("x")
        assertThat(repo.preferences.first().lastSearchQueries).containsExactly("tatort")
    }
}
