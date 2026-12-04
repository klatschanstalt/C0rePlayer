package com.c0replayer.core.datastore

import com.c0replayer.core.datastore.crypto.EncryptedJsonSerializer
import com.c0replayer.core.model.ChannelLayout
import com.c0replayer.core.model.PlayerSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlayerSettingsCompatTest {
    private val json = EncryptedJsonSerializer.json

    @Test
    fun oldJsonWithoutNewFields_decodesWithDefaults() {
        val old = """{"audioDelayMs":120,"subtitlesEnabled":true,"nightMode":true,"subtitleStyle":{"textSizeScale":1.5}}"""
        val decoded = json.decodeFromString(PlayerSettings.serializer(), old)
        assertThat(decoded.audioDelayMs).isEqualTo(120)
        assertThat(decoded.forcedSubtitlesOnly).isFalse()
        assertThat(decoded.dialogBoost).isFalse()
        assertThat(decoded.channelLayout).isEqualTo(ChannelLayout.AUTO)
        assertThat(decoded.subtitleStyle.bottomPaddingFraction).isEqualTo(0.08f)
    }

    @Test
    fun newFields_roundTrip() {
        val s = PlayerSettings(forcedSubtitlesOnly = true, dialogBoost = true, channelLayout = ChannelLayout.STEREO)
        assertThat(json.decodeFromString(PlayerSettings.serializer(), json.encodeToString(PlayerSettings.serializer(), s))).isEqualTo(s)
    }
}
