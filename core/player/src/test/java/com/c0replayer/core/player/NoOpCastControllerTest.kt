package com.c0replayer.core.player

import com.c0replayer.core.player.cast.NoOpCastController
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NoOpCastControllerTest {
    @Test
    fun neverAvailableNeverCasting() {
        val cast = NoOpCastController
        cast.initialize()
        cast.startDiscovery()
        cast.selectRoute("any")
        assertThat(cast.isAvailable.value).isFalse()
        assertThat(cast.isCasting.value).isFalse()
        assertThat(cast.lastError.value).isNull()
        assertThat(cast.routes.value).isEmpty()
        assertThat(cast.connectedRouteName()).isNull()
        cast.stopCasting()
        cast.stopDiscovery()
        cast.clearError()
        cast.release()
        assertThat(cast.isAvailable.value).isFalse()
    }
}
