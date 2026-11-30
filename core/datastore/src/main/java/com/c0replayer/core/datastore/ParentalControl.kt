package com.c0replayer.core.datastore

import androidx.datastore.core.DataStore
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.datastore.crypto.PinHasher
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

sealed interface PinCheck {
    data object Success : PinCheck
    data object NoPinSet : PinCheck
    data class Wrong(val remainingAttempts: Int) : PinCheck

    /** [untilMs] ist ein Wanduhr-Zeitpunkt und dient nur der Anzeige. */
    data class LockedOut(val untilMs: Long) : PinCheck
}

/**
 * Kindersicherung: speichert nur einen PBKDF2-Hash des PINs. Nach [MAX_ATTEMPTS] Fehlversuchen wird die
 * Eingabe für eine exponentiell wachsende Dauer gesperrt (Brute-Force-Schutz).
 *
 * Die Sperre wird über die monotone [BootClock] (elapsedRealtime + Boot-Zähler) gemessen, damit sie sich
 * nicht durch Vorstellen der Systemuhr umgehen lässt. Nach einem Neustart ist die verstrichene Zeit nicht
 * mehr nachweisbar – die Sperre gilt dann konservativ erneut für die volle Dauer ab dem Neustart.
 */
@Singleton
class ParentalControl @Inject constructor(
    private val store: DataStore<SecureData>,
    private val hasher: PinHasher,
    private val clock: Clock,
    private val bootClock: BootClock,
) {
    val isPinSet: Flow<Boolean> = store.data.map { it.parentalPin != null }.distinctUntilChanged()

    suspend fun setPin(newPin: String, currentPin: String? = null): PinCheck {
        val data = store.data.first()
        if (data.parentalPin != null) {
            val check = verify(currentPin.orEmpty())
            if (check != PinCheck.Success) return check
        }
        val hash = hasher.hash(newPin)
        store.updateData { it.withoutLock().copy(parentalPin = hash, failedPinAttempts = 0) }
        return PinCheck.Success
    }

    suspend fun clearPin(currentPin: String): PinCheck {
        val check = verify(currentPin)
        if (check == PinCheck.Success) store.updateData { it.withoutLock().copy(parentalPin = null, failedPinAttempts = 0) }
        return check
    }

    suspend fun verify(pin: String): PinCheck {
        val data = store.data.first()
        val stored = data.parentalPin ?: return PinCheck.NoPinSet
        if (data.hasLock()) activeLock()?.let { return it }

        if (hasher.verify(pin, stored)) {
            if (data.failedPinAttempts != 0 || data.hasLock()) {
                store.updateData { it.withoutLock().copy(failedPinAttempts = 0) }
            }
            return PinCheck.Success
        }

        var result: PinCheck = PinCheck.Wrong(0)
        store.updateData { current ->
            val attempts = current.failedPinAttempts + 1
            if (attempts % MAX_ATTEMPTS == 0) {
                val rounds = attempts / MAX_ATTEMPTS
                val lockMs = BASE_LOCK_MS shl (rounds - 1).coerceAtMost(MAX_LOCK_SHIFT)
                val wallNow = clock.nowMs()
                result = PinCheck.LockedOut(wallNow + lockMs)
                current.startLock(lockMs, wallNow).copy(failedPinAttempts = attempts)
            } else {
                result = PinCheck.Wrong(MAX_ATTEMPTS - attempts % MAX_ATTEMPTS)
                current.copy(failedPinAttempts = attempts)
            }
        }
        return result
    }

    /**
     * Prüft eine gespeicherte Sperre gegen die monotone Uhr. Liefert [PinCheck.LockedOut], solange sie
     * aktiv ist, sonst `null`. Abgelaufene Sperren werden entfernt, nach einem Neustart wird sie neu
     * gestartet, Altbestände (nur Wanduhr-Feld) werden in das monotone Format überführt.
     */
    private suspend fun activeLock(): PinCheck.LockedOut? {
        var result: PinCheck.LockedOut? = null
        store.updateData { current ->
            val wallNow = clock.nowMs()
            when {
                current.pinLockDurationMs > 0 -> {
                    val duration = current.pinLockDurationMs
                    if (isSameBoot(current, wallNow)) {
                        val remaining = current.pinLockStartElapsed + duration - bootClock.elapsedRealtimeMs()
                        if (remaining > 0) {
                            result = PinCheck.LockedOut(wallNow + remaining)
                            current
                        } else {
                            current.withoutLock()
                        }
                    } else {
                        result = PinCheck.LockedOut(wallNow + duration)
                        current.startLock(duration, wallNow)
                    }
                }
                current.pinLockedUntil > 0 -> {
                    // Altbestand aus Versionen mit reiner Wanduhr-Sperre.
                    val remaining = (current.pinLockedUntil - wallNow).coerceAtMost(MAX_LOCK_MS)
                    if (remaining > 0) {
                        result = PinCheck.LockedOut(wallNow + remaining)
                        current.startLock(remaining, wallNow)
                    } else {
                        current.withoutLock()
                    }
                }
                else -> current
            }
        }
        return result
    }

    private fun isSameBoot(data: SecureData, wallNow: Long): Boolean {
        val elapsed = bootClock.elapsedRealtimeMs()
        if (elapsed < data.pinLockStartElapsed) return false
        val boot = bootClock.bootCount()
        val unknown = BootClock.UNKNOWN_BOOT_COUNT
        if (boot != unknown && data.pinLockBootCount != unknown) return boot == data.pinLockBootCount
        // Ohne Boot-Zähler: grob geschätzter Boot-Zeitpunkt. Größere Uhrverstellungen werden dabei als
        // Neustart gewertet – das verlängert die Sperre höchstens, verkürzt sie aber nie.
        val bootWall = wallNow - elapsed
        return abs(bootWall - data.pinLockBootWallMs) <= BOOT_WALL_TOLERANCE_MS
    }

    private fun SecureData.startLock(durationMs: Long, wallNow: Long): SecureData {
        val elapsed = bootClock.elapsedRealtimeMs()
        return copy(
            pinLockedUntil = wallNow + durationMs,
            pinLockStartElapsed = elapsed,
            pinLockDurationMs = durationMs,
            pinLockBootCount = bootClock.bootCount(),
            pinLockBootWallMs = wallNow - elapsed,
        )
    }

    private fun SecureData.hasLock(): Boolean = pinLockDurationMs > 0 || pinLockedUntil > 0

    private fun SecureData.withoutLock(): SecureData = copy(
        pinLockedUntil = 0,
        pinLockStartElapsed = 0,
        pinLockDurationMs = 0,
        pinLockBootCount = BootClock.UNKNOWN_BOOT_COUNT,
        pinLockBootWallMs = 0,
    )

    companion object {
        const val MAX_ATTEMPTS = 5
        const val BASE_LOCK_MS = 30_000L
        private const val MAX_LOCK_SHIFT = 6
        const val MAX_LOCK_MS = BASE_LOCK_MS * 64 // = BASE_LOCK_MS shl MAX_LOCK_SHIFT
        private const val BOOT_WALL_TOLERANCE_MS = 10 * 60_000L
    }
}
