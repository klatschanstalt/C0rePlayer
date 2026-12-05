package com.c0replayer.core.player.engine

import android.os.Looper
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.text.TextOutput
import com.c0replayer.core.player.text.SubtitleOffset
import com.c0replayer.core.player.text.SubtitleOffsetRenderer
import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import android.net.Uri
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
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
import com.c0replayer.core.model.ChannelLayout
import com.c0replayer.core.model.DecoderMode
import com.c0replayer.core.model.PlayerSettings
import com.c0replayer.core.model.UserAgents
import com.c0replayer.core.player.audio.AudioDelayProcessor
import com.c0replayer.core.player.audio.DownmixProcessor
import com.c0replayer.core.player.audio.DynamicRangeCompressor
import com.c0replayer.core.player.audio.LoudnessNormalizer
import com.c0replayer.core.player.download.OfflineDownloadManager
import com.c0replayer.core.player.multiview.DecoderPreference
import com.c0replayer.core.player.multiview.SlotPlan
import com.c0replayer.core.player.network.SchemeRoutingDataSourceFactory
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
        val compressor: DynamicRangeCompressor,
        /** Systemeffekt „Lautstärke angleichen“; wird nur vom Haupt-Player an die Audio-Session gehängt. */
        val loudness: LoudnessNormalizer,
        /** HTTP-Header (User-Agent/Referrer) des Players; lassen sich ohne Neubau des Players austauschen. */
        val httpHeaders: SwitchableHttpDataSourceFactory,
        /** Stereo-Downmix für Mehrkanal-PCM (Kanal-Layout). */
        val downmix: DownmixProcessor,
        /** Untertitel-Versatz der Sitzung (live änderbar). */
        val subtitleOffset: SubtitleOffset = SubtitleOffset(),
    )

    fun dataSourceFactory(userAgent: String? = null, referrer: String? = null): DataSource.Factory =
        cachingDataSourceFactory(SwitchableHttpDataSourceFactory(okHttpClient, userAgent, referrer))

    private fun cachingDataSourceFactory(http: DataSource.Factory): DataSource.Factory =
        // UDP/RTP direkt (eigene DataSource mit RTP-Entpackung); alles andere bevorzugt aus dem
        // Offline-Cache, sonst über das Netz.
        SchemeRoutingDataSourceFactory(downloads.cacheReadingFactory(DefaultDataSource.Factory(context, http)))

    fun build(
        settings: PlayerSettings,
        isLive: () -> Boolean,
        slotPlan: SlotPlan? = null,
        userAgent: String? = null,
        referrer: String? = null,
    ): Built {
        val audioDelay = AudioDelayProcessor().apply { delayMs = settings.audioDelayMs }
        val compressor = DynamicRangeCompressor().apply { enabled = settings.nightMode }
        val loudness = LoudnessNormalizer().apply {
            enabled = settings.loudnessNormalization
            dialogBoost = settings.dialogBoost
        }
        val downmix = DownmixProcessor().apply { enabled = settings.channelLayout == ChannelLayout.STEREO }
        val preferSoftware = slotPlan?.decoder == DecoderPreference.SOFTWARE || settings.decoderMode == DecoderMode.SOFTWARE_PREFERRED
        val hardwareOnly = slotPlan?.decoder != DecoderPreference.SOFTWARE && settings.decoderMode == DecoderMode.HARDWARE_ONLY

        val subtitleOffset = SubtitleOffset()
        val renderersFactory = OffsetRenderersFactory(context, subtitleOffset) { ctx, floatOutput, outputParams ->
            // Der dritte Parameter steuert die Wiedergabegeschwindigkeit über das Audio-Ausgabegerät; Media3 1.11
            // benennt den Builder-Setter in setEnableAudioOutputPlaybackParameters um (gleiche Bedeutung).
            DefaultAudioSink.Builder(ctx)
                .setEnableFloatOutput(floatOutput)
                .setEnableAudioOutputPlaybackParameters(outputParams)
                .setAudioProcessors(arrayOf(downmix, audioDelay, compressor))
                .build()
        }
            // Strikter HW-Modus: kein Decoder-Fallback (ein fehlgeschlagener Hardware-Decoder darf nicht still auf
            // einen anderen Decoder ausweichen). Die FFmpeg-Erweiterung ist rein audioseitig; es gibt keine
            // Software-Video-Erweiterung, die den Filter umgehen könnte.
            .setEnableDecoderFallback(!hardwareOnly)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setMediaCodecSelector(codecSelector(preferSoftware, hardwareOnly))

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setTunnelingEnabled(settings.tunneling && slotPlan == null)
                .setPreferredAudioLanguage(settings.preferredAudioLanguage)
                .apply { applyTextAndChannelPreferences(settings) }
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

        val httpHeaders = SwitchableHttpDataSourceFactory(okHttpClient, userAgent, referrer)
        val mediaSourceFactory = DefaultMediaSourceFactory(cachingDataSourceFactory(httpHeaders))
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

        return Built(player, trackSelector, audioDelay, compressor, loudness, httpHeaders, downmix, subtitleOffset)
    }

    private fun codecSelector(preferSoftware: Boolean, hardwareOnly: Boolean): MediaCodecSelector =
        MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val all = MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
            when {
                // Audio-Decoder nie einschränken; nur Video wird priorisiert/gefiltert.
                !DecoderSelection.isVideo(mimeType) -> all
                // Leere Liste ist gewollt: der Player meldet dann einen Decoderfehler (klare Meldung im Overlay).
                hardwareOnly -> DecoderSelection.hardwareOnly(all) { it.hardwareAccelerated }
                preferSoftware -> DecoderSelection.softwarePreferred(all) { it.softwareOnly }
                else -> all
            }
        }
}

/**
 * HTTP-[DataSource.Factory], deren User-Agent/Referrer zur Laufzeit ausgetauscht werden können. Jede neue
 * [DataSource] übernimmt die zum Erstellungszeitpunkt gültigen Header – so kann der Haupt-Player beim
 * Wechsel auf eine Quelle mit anderen Headern weiterverwendet werden (MediaSession/PlayerView behalten
 * dieselbe Instanz).
 */
@UnstableApi
class SwitchableHttpDataSourceFactory(
    private val okHttpClient: OkHttpClient,
    userAgent: String? = null,
    referrer: String? = null,
) : DataSource.Factory {
    @Volatile
    var headers: Pair<String?, String?> = userAgent to referrer
        private set

    fun update(userAgent: String?, referrer: String?) {
        if (userAgent != headers.first) preferredIndex = 0
        headers = userAgent to referrer
    }

    /** Index des zuletzt erfolgreichen User-Agents (nur im Speicher); wird bei Listenwechsel zurückgesetzt. */
    @Volatile
    private var preferredIndex = 0

    override fun createDataSource(): DataSource {
        val (rawUserAgent, referrer) = headers
        val agents = UserAgents.parse(rawUserAgent)
        fun build(agent: String?): DataSource = OkHttpDataSource.Factory(okHttpClient).apply {
            agent?.let(::setUserAgent)
            referrer?.let { setDefaultRequestProperties(mapOf("Referer" to it)) }
        }.createDataSource()
        if (agents.size <= 1) return build(agents.firstOrNull())
        return UserAgentFallbackDataSource(agents, preferredIndex.coerceIn(0, agents.lastIndex), ::build) { preferredIndex = it }
    }
}

/**
 * [DataSource] mit User-Agent-Fallback: Antwortet der Server beim Öffnen mit 401/403
 * ([UserAgents.PLAYBACK_RETRY_CODES]), wird die Verbindung mit dem nächsten User-Agent der Liste erneut
 * geöffnet – ohne den Player neu zu bauen. Der zuerst gewählte (zuletzt erfolgreiche) Eintrag wird bevorzugt.
 */
@UnstableApi
class UserAgentFallbackDataSource(
    private val agents: List<String>,
    private val startIndex: Int,
    private val create: (String) -> DataSource,
    private val onSuccess: (Int) -> Unit = {},
) : DataSource {
    private var current: DataSource? = null
    private val listeners = mutableListOf<TransferListener>()

    override fun addTransferListener(transferListener: TransferListener) {
        listeners += transferListener
        current?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val order = listOf(startIndex) + agents.indices.filter { it != startIndex }
        for ((position, index) in order.withIndex()) {
            val source = create(agents[index])
            listeners.forEach(source::addTransferListener)
            try {
                val length = source.open(dataSpec)
                current = source
                onSuccess(index)
                return length
            } catch (e: HttpDataSource.InvalidResponseCodeException) {
                runCatching { source.close() }
                if (e.responseCode !in UserAgents.PLAYBACK_RETRY_CODES || position == order.lastIndex) throw e
            }
        }
        throw IllegalStateException("Keine User-Agent-Variante")
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        current?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = current?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = current?.responseHeaders ?: emptyMap()

    override fun close() {
        try {
            current?.close()
        } finally {
            current = null
        }
    }
}

/**
 * Untertitel-/Kanal-Vorgaben des Track-Selectors. „Nur erzwungene Untertitel“: keine bevorzugte Sprache, nicht
 * erzwungene Standardspuren werden ignoriert (Media3 wählt erzwungene Spuren passend zur Audiosprache selbst);
 * der Text-Renderer bleibt dafür aktiv. Stereo-Layout bevorzugt Spuren mit höchstens zwei Kanälen.
 */
@UnstableApi
internal fun DefaultTrackSelector.Parameters.Builder.applyTextAndChannelPreferences(settings: PlayerSettings) {
    val forced = settings.forcedSubtitlesOnly
    setPreferredTextLanguage(if (forced) null else settings.preferredSubtitleLanguage)
    setIgnoredTextSelectionFlags(if (forced) C.SELECTION_FLAG_DEFAULT else 0)
    setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !settings.subtitlesEnabled && !forced)
    setMaxAudioChannelCount(if (settings.channelLayout == ChannelLayout.STEREO) 2 else Int.MAX_VALUE)
}

/**
 * Renderer-Fabrik des Players: hüllt jeden Text-Renderer in [SubtitleOffsetRenderer] (Untertitel-Versatz, den Media3
 * nicht anbietet) und baut die Audio-Ausgabe über [audioSink].
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class OffsetRenderersFactory(
    context: Context,
    private val subtitleOffset: SubtitleOffset,
    private val audioSink: (context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean) -> AudioSink,
) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink =
        audioSink(context, enableFloatOutput, enableAudioOutputPlaybackParams)

    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>,
    ) {
        val text = ArrayList<Renderer>()
        super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, text)
        text.mapTo(out) { SubtitleOffsetRenderer(it, subtitleOffset) }
    }
}
