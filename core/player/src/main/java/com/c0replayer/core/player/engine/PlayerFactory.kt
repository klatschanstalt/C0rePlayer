package com.c0replayer.core.player.engine

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.c0replayer.core.model.DecoderMode
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.core.player.audio.AudioDelayProcessor
import com.c0replayer.core.player.download.OfflineDownloadManager
import com.c0replayer.core.player.multiview.DecoderPreference
import com.c0replayer.core.player.multiview.SlotPlan
import com.c0replayer.core.player.reconnect.SmartReconnectLoadErrorPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.OkHttpClient

/** Baut konsistent konfigurierte ExoPlayer-Instanzen (Haupt-Player und Multi-View-Slots). */
@UnstableApi
@Singleton
class PlayerFactory @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val downloads: OfflineDownloadManager,
) {
    data class Built(
        val player: ExoPlayer,
        val trackSelector: DefaultTrackSelector,
        val audioDelay: AudioDelayProcessor,
    )

    fun dataSourceFactory(userAgent: String? = null, referrer: String? = null): DataSource.Factory {
        val http = OkHttpDataSource.Factory(okHttpClient).apply {
            userAgent?.let(::setUserAgent)
            referrer?.let { setDefaultRequestProperties(mapOf("Referer" to it)) }
        }
        // Offline-Downloads werden bevorzugt aus dem Cache gelesen, sonst über das Netz.
        return downloads.cacheReadingFactory(DefaultDataSource.Factory(context, http))
    }

    fun build(
        settings: PlayerSettings,
        isLive: () -> Boolean,
        slotPlan: SlotPlan? = null,
        userAgent: String? = null,
        referrer: String? = null,
    ): Built {
        val audioDelay = AudioDelayProcessor().apply { delayMs = settings.audioDelayMs }
        val preferSoftware = slotPlan?.decoder == DecoderPreference.SOFTWARE || settings.decoderMode == DecoderMode.SOFTWARE_PREFERRED
        val hardwareOnly = slotPlan?.decoder != DecoderPreference.SOFTWARE && settings.decoderMode == DecoderMode.HARDWARE_ONLY

        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(audioDelay))
                    .build()
        }
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setMediaCodecSelector(codecSelector(preferSoftware, hardwareOnly))

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setTunnelingEnabled(settings.tunneling && slotPlan == null)
                .setPreferredAudioLanguage(settings.preferredAudioLanguage)
                .setPreferredTextLanguage(settings.preferredSubtitleLanguage)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !settings.subtitlesEnabled)
                .apply {
                    if (slotPlan != null && !slotPlan.isUnlimited) {
                        setMaxVideoSize(Int.MAX_VALUE, slotPlan.maxVideoHeight)
                        setMaxVideoBitrate(slotPlan.maxVideoBitrate)
                        setExceedVideoConstraintsIfNecessary(true)
                    }
                }
                .build()
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                settings.minBufferMs,
                settings.maxBufferMs.coerceAtLeast(settings.minBufferMs),
                DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS,
                DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
            )
            .build()

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory(userAgent, referrer))
            .setLoadErrorHandlingPolicy(
                SmartReconnectLoadErrorPolicy(isLive = isLive, maxLiveRetries = settings.maxReconnectAttempts.coerceAtLeast(1) * 2),
            )

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                /* handleAudioFocus = */ slotPlan == null || slotPlan.slot == 0,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(settings.seekIncrementMs.toLong())
            .setSeekForwardIncrementMs(settings.seekIncrementMs.toLong())
            .build()

        return Built(player, trackSelector, audioDelay)
    }

    private fun codecSelector(preferSoftware: Boolean, hardwareOnly: Boolean): MediaCodecSelector =
        MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val all = MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
            when {
                // Audio-Decoder nie einschränken; nur Video wird priorisiert/gefiltert.
                !mimeType.startsWith("video/") -> all
                hardwareOnly -> all.filter { it.hardwareAccelerated }.ifEmpty { all }
                preferSoftware -> all.sortedByDescending { it.softwareOnly }
                else -> all
            }
        }
}
