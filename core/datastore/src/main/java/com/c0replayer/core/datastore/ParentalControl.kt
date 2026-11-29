package com.c0replayer.core.datastore

import androidx.datastore.core.DataStore
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.datastore.crypto.PinHasher
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

sealed interface PinCheck {
    data object Success : PinCheck
    data object NoPinSet : PinCheck
    data class Wrong(val remainingAttempts: Int) : PinCheck
    data class LockedOut(val untilMs: Long) : PinCheck
}

/**
 * Kindersicherung: speichert nur einen PBKDF2-Hash des PINs. Nach [MAX_ATTEMPTS] Fehlversuchen wird die
 * Eingabe für eine exponentiell wachsende Dauer gesperrt (Brute-Force-Schutz).
 */
@Singleton
class ParentalControl @Inject constructor(
    private val store: DataStore<SecureData>,
    private val hasher: PinHasher,
    private val clock: Clock,
) {
    val isPinSet: Flow<Boolean> = store.data.map { it.parentalPin != null }.distinctUntilChanged()

    suspend fun setPin(newPin: String, currentPin: String? = null): PinCheck {
        val data = store.data.first()
        if (data.parentalPin != null) {
            val check = verify(currentPin.orEmpty())
            if (check != PinCheck.Success) return check
        }
        val hash = hasher.hash(newPin)
        store.updateData { it.copy(parentalPin = hash, failedPinAttempts = 0, pinLockedUntil = 0) }
        return PinCheck.Success
    }

    suspend fun clearPin(currentPin: String): PinCheck {
        val check = verify(currentPin)
        if (check == PinCheck.Success) store.updateData { it.copy(parentalPin = null, failedPinAttempts = 0, pinLockedUntil = 0) }
        return check
    }

    suspend fun verify(pin: String): PinCheck {
        val data = store.data.first()
        val stored = data.parentalPin ?: return PinCheck.NoPinSet
        val now = clock.nowMs()
        if (data.pinLockedUntil > now) return PinCheck.LockedOut(data.pinLockedUntil)

        if (hasher.verify(pin, stored)) {
            if (data.failedPinAttempts != 0) store.updateData { it.copy(failedPinAttempts = 0, pinLockedUntil = 0) }
            return PinCheck.Success
        }

        var result: PinCheck = PinCheck.Wrong(0)
        store.updateData { current ->
            val attempts = current.failedPinAttempts + 1
            if (attempts % MAX_ATTEMPTS == 0) {
                val rounds = attempts / MAX_ATTEMPTS
                val lockMs = BASE_LOCK_MS shl (rounds - 1).coerceAtMost(6)
                result = PinCheck.LockedOut(now + lockMs)
                current.copy(failedPinAttempts = attempts, pinLockedUntil = now + lockMs)
            } else {
                result = PinCheck.Wrong(MAX_ATTEMPTS - attempts % MAX_ATTEMPTS)
                current.copy(failedPinAttempts = attempts)
            }
        }
        return result
    }

    companion object {
        const val MAX_ATTEMPTS = 5
        const val BASE_LOCK_MS = 30_000L
    }
}
