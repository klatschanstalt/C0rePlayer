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
        val boot = FakeBootClock()
        val control = ParentalControl(secureStore(tempFile()), PinHasher(iterations = 1_000), { now }, boot)
        assertThat(control.verify("0000")).isEqualTo(PinCheck.NoPinSet)
        assertThat(control.setPin("2468")).isEqualTo(PinCheck.Success)
        assertThat(control.isPinSet.first()).isTrue()

        repeat(4) { assertThat(control.verify("1111")).isInstanceOf(PinCheck.Wrong::class.java) }
        val locked = control.verify("1111")
        assertThat(locked).isEqualTo(PinCheck.LockedOut(now + ParentalControl.BASE_LOCK_MS))
        assertThat(control.verify("2468")).isInstanceOf(PinCheck.LockedOut::class.java)

        now += ParentalControl.BASE_LOCK_MS + 1
        boot.elapsed += ParentalControl.BASE_LOCK_MS + 1
        assertThat(control.verify("2468")).isEqualTo(PinCheck.Success)
        assertThat(control.setPin("1357", currentPin = "0000")).isInstanceOf(PinCheck.Wrong::class.java)
        assertThat(control.setPin("1357", currentPin = "2468")).isEqualTo(PinCheck.Success)
        assertThat(control.clearPin("1357")).isEqualTo(PinCheck.Success)
        assertThat(control.isPinSet.first()).isFalse()
    }

    private class FakeBootClock(var elapsed: Long = 50_000L, var boots: Int = 7) : BootClock {
        override fun elapsedRealtimeMs(): Long = elapsed
        override fun bootCount(): Int = boots
    }

    private suspend fun ParentalControl.lockOut() {
        repeat(ParentalControl.MAX_ATTEMPTS) { verify("1111") }
    }

    @Test
    fun parentalLock_isNotLiftedByAdvancingWallClock() = runTest {
        var now = 1_000_000L
        val boot = FakeBootClock()
        val control = ParentalControl(secureStore(tempFile()), PinHasher(iterations = 1_000), { now }, boot)
        control.setPin("2468")
        control.lockOut()

        now += 24 * 60 * 60 * 1000L // Systemuhr um einen Tag vorgestellt
        assertThat(control.verify("2468")).isInstanceOf(PinCheck.LockedOut::class.java)

        now -= 48 * 60 * 60 * 1000L // ... oder zurückgestellt
        assertThat(control.verify("2468")).isInstanceOf(PinCheck.LockedOut::class.java)
    }

    @Test
    fun parentalLock_expiresAfterDurationInElapsedRealtime() = runTest {
        val now = 1_000_000L
        val boot = FakeBootClock()
        val control = ParentalControl(secureStore(tempFile()), PinHasher(iterations = 1_000), { now }, boot)
        control.setPin("2468")
        control.lockOut()

        boot.elapsed += ParentalControl.BASE_LOCK_MS - 1
        assertThat(control.verify("2468")).isEqualTo(PinCheck.LockedOut(now + 1))

        boot.elapsed += 1
        assertThat(control.verify("2468")).isEqualTo(PinCheck.Success)
    }

    @Test
    fun parentalLock_restartsAfterReboot() = runTest {
        val now = 1_000_000L
        val boot = FakeBootClock(elapsed = 500_000L, boots = 7)
        val control = ParentalControl(secureStore(tempFile()), PinHasher(iterations = 1_000), { now }, boot)
        control.setPin("2468")
        control.lockOut()

        // Neustart: elapsedRealtime beginnt von vorn, Boot-Zähler erhöht.
        boot.elapsed = 10_000L
        boot.boots = 8
        assertThat(control.verify("2468")).isEqualTo(PinCheck.LockedOut(now + ParentalControl.BASE_LOCK_MS))

        // Auch bei langer Uptime nach dem Neustart (elapsed > gespeicherter Start) zählt der Boot-Zähler.
        boot.elapsed = ParentalControl.BASE_LOCK_MS - 1 + 10_000L
        assertThat(control.verify("2468")).isInstanceOf(PinCheck.LockedOut::class.java)

        boot.elapsed = ParentalControl.BASE_LOCK_MS + 10_000L
        assertThat(control.verify("2468")).isEqualTo(PinCheck.Success)
    }

    @Test
    fun parentalLock_detectsRebootWithoutBootCounterViaElapsedDecrease() = runTest {
        val now = 1_000_000L
        val boot = FakeBootClock(elapsed = 500_000L, boots = BootClock.UNKNOWN_BOOT_COUNT)
        val control = ParentalControl(secureStore(tempFile()), PinHasher(iterations = 1_000), { now }, boot)
        control.setPin("2468")
        control.lockOut()

        boot.elapsed = 1_000L
        assertThat(control.verify("2468")).isEqualTo(PinCheck.LockedOut(now + ParentalControl.BASE_LOCK_MS))
    }

    @Test
    fun parentalLock_migratesLegacyWallClockLock() = runTest {
        var now = 1_000_000L
        val boot = FakeBootClock()
        val store = secureStore(tempFile())
        val control = ParentalControl(store, PinHasher(iterations = 1_000), { now }, boot)
        control.setPin("2468")
        // Altbestand: nur pinLockedUntil gesetzt, keine Monotonie-Felder.
        store.updateData { it.copy(failedPinAttempts = 5, pinLockedUntil = now + 20_000L) }

        assertThat(control.verify("2468")).isEqualTo(PinCheck.LockedOut(now + 20_000L))
        now += 24 * 60 * 60 * 1000L // Uhr vorstellen hebt auch die migrierte Sperre nicht auf
        assertThat(control.verify("2468")).isInstanceOf(PinCheck.LockedOut::class.java)
        boot.elapsed += 20_000L
        assertThat(control.verify("2468")).isEqualTo(PinCheck.Success)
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

    @Test
    fun userPreferences_oldJsonWithoutExpertModeDecodesWithDefault() {
        // Altbestand ohne das Feld „expertMode“: muss kompatibel mit Default false gelesen werden.
        val legacy = """{"themeMode":"DARK","oledBlack":true}"""
        val prefs = EncryptedJsonSerializer.json.decodeFromString(UserPreferences.serializer(), legacy)
        assertThat(prefs.expertMode).isFalse()
        assertThat(prefs.oledBlack).isTrue()
        assertThat(prefs.themeMode).isEqualTo(ThemeMode.DARK)
    }

    @Test
    fun playerSettings_oldJsonWithoutNewPlaybackFlagsDecodesWithDefaultsOff() {
        // Altbestand ohne „loudnessNormalization“/„offerExternalPlayerOnError“: Standard aus, bestehende Werte bleiben.
        val legacy = """{"player":{"audioDelayMs":120,"nightMode":true,"smartReconnect":false}}"""
        val prefs = EncryptedJsonSerializer.json.decodeFromString(UserPreferences.serializer(), legacy)
        assertThat(prefs.player.loudnessNormalization).isFalse()
        assertThat(prefs.player.offerExternalPlayerOnError).isFalse()
        assertThat(prefs.player.audioDelayMs).isEqualTo(120)
        assertThat(prefs.player.nightMode).isTrue()
        assertThat(prefs.player.smartReconnect).isFalse()
    }
}
