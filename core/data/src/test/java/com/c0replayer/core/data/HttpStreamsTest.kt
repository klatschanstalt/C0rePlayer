package com.c0replayer.core.data

import com.c0replayer.core.common.AppError
import com.c0replayer.core.data.sync.HttpStreams
import com.google.common.truth.Truth.assertThat
import java.io.IOException
import org.junit.Test

class HttpStreamsTest {
    @Test
    fun toAppError_redactsCredentialsInExceptionMessages() {
        val error = HttpStreams.toAppError(
            IOException("unexpected end of stream on http://host.example.invalid:8080/geheimuser/geheimpass/4711.ts"),
        )
        assertThat(error).isInstanceOf(AppError.Network::class.java)
        assertThat(error.message).doesNotContain("geheimuser")
        assertThat(error.message).doesNotContain("geheimpass")
        assertThat(error.message).contains("host.example.invalid:8080/***/***/4711.ts")
    }

    @Test
    fun describe_redactsQueryCredentials() {
        val message = HttpStreams.describe(
            IllegalStateException("Fehler bei https://host.example.invalid/get.php?username=geheimuser&password=geheimpass&type=m3u"),
        )
        assertThat(message).doesNotContain("geheimuser")
        assertThat(message).doesNotContain("geheimpass")
        assertThat(message).contains("type=m3u")
    }

    @Test
    fun toAppError_keepsFixedHttpMessages() {
        assertThat(HttpStreams.toAppError(HttpStreams.HttpStatusException(500)).message).isEqualTo("Server-Fehler (HTTP 500)")
        assertThat(HttpStreams.toAppError(HttpStreams.HttpStatusException(401))).isInstanceOf(AppError.Unauthorized::class.java)
    }
}
