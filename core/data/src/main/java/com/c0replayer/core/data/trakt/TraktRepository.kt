package com.c0replayer.core.data.trakt

import com.c0replayer.core.common.AppResult
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.datastore.SecureStorage
import com.c0replayer.core.datastore.TraktTokens
import com.c0replayer.core.network.trakt.TraktClient
import com.c0replayer.core.network.trakt.TraktDevicePollResult
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

sealed interface TraktLoginState {
    data object Idle : TraktLoginState
    data class AwaitingUser(val userCode: String, val verificationUrl: String) : TraktLoginState
    data object Connected : TraktLoginState
    data class Failed(val message: String) : TraktLoginState
}

/** Trakt-Konto verbinden (Device-Flow) und trennen. Client-ID/Secret stammen aus den Einstellungen des Benutzers. */
@Singleton
class TraktRepository @Inject constructor(
    private val secureStorage: SecureStorage,
    private val traktClient: TraktClient,
    private val clock: Clock,
) {
    val connected: Flow<Boolean> = secureStorage.traktConnected
    val configured: Flow<Boolean> = secureStorage.traktConfigured

    suspend fun saveClient(clientId: String, clientSecret: String) = secureStorage.setTraktClient(clientId, clientSecret)

    suspend fun disconnect() = secureStorage.setTraktTokens(null)

    /** Code anzeigen → Benutzer bestätigt auf trakt.tv/activate → App fragt im vorgegebenen Intervall nach. */
    fun login(): Flow<TraktLoginState> = flow {
        val (clientId, secret) = secureStorage.traktClient() ?: run {
            emit(TraktLoginState.Failed("Bitte zuerst Client-ID und Client-Secret eintragen"))
            return@flow
        }
        val code = when (val r = traktClient.requestDeviceCode(clientId)) {
            is AppResult.Success -> r.data
            is AppResult.Error -> {
                emit(TraktLoginState.Failed(r.message))
                return@flow
            }
        }
        emit(TraktLoginState.AwaitingUser(code.userCode, code.verificationUrl))
        var interval = code.intervalSec.coerceAtLeast(1) * 1000
        val deadline = clock.nowMs() + code.expiresInSec * 1000
        while (clock.nowMs() < deadline) {
            delay(interval)
            val poll = traktClient.pollDeviceToken(clientId, secret, code.deviceCode)
            if (poll !is AppResult.Success) continue
            when (val result = poll.data) {
                is TraktDevicePollResult.Authorized -> {
                    secureStorage.setTraktTokens(TraktTokens(result.token.accessToken, result.token.refreshToken, result.token.expiresAtMs))
                    emit(TraktLoginState.Connected)
                    return@flow
                }
                TraktDevicePollResult.Pending -> Unit
                TraktDevicePollResult.SlowDown -> interval += 1000
                TraktDevicePollResult.Denied -> {
                    emit(TraktLoginState.Failed("Anmeldung wurde abgelehnt"))
                    return@flow
                }
                else -> {
                    emit(TraktLoginState.Failed("Code abgelaufen oder ungültig – bitte erneut versuchen"))
                    return@flow
                }
            }
        }
        emit(TraktLoginState.Failed("Code abgelaufen – bitte erneut versuchen"))
    }
}
