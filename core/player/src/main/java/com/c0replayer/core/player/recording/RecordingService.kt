package com.c0replayer.core.player.recording

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.util.UnstableApi
import com.c0replayer.core.player.R
import dagger.hilt.android.AndroidEntryPoint
import java.io.BufferedOutputStream
import java.io.FileOutputStream
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Vordergrunddienst für laufende Aufnahmen (mehrere parallel möglich). Die Benachrichtigung zeigt die
 * laufenden Aufnahmen und bietet „Alle stoppen“. Gestoppte oder abgelaufene Aufnahmen bleiben mit dem
 * bisher Aufgenommenen erhalten.
 */
@UnstableApi
@AndroidEntryPoint
class RecordingService : Service() {
    @Inject lateinit var store: RecordingStore
    @Inject lateinit var recorder: StreamRecorder
    @Inject lateinit var controller: RecordingController

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jobs = mutableMapOf<String, Job>()
    private val titles = mutableMapOf<String, String>()
    private var timedOut = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                // Pflicht: innerhalb weniger Sekunden in den Vordergrund, sonst beendet Android den Dienst.
                startInForeground()
                requestFrom(intent)?.let(::launchRecording) ?: stopIfIdle()
            }
            ACTION_STOP -> intent.getStringExtra(EXTRA_ID)?.let { jobs[it]?.cancel() } ?: stopIfIdle()
            ACTION_STOP_ALL -> jobs.values.toList().forEach { it.cancel() }.also { stopIfIdle() }
            else -> stopIfIdle()
        }
        return START_NOT_STICKY
    }

    /**
     * Android 15+: dataSync-Zeitlimit erreicht. Alle Aufnahmen laufen über denselben Pfad wie "Alle stoppen"
     * (Abbruch, dann Finalisierung in `finally`), der Nutzer wird benachrichtigt. Ein Watchdog beendet den
     * Dienst spätestens nach kurzer Zeit, damit das System keine RemoteServiceException auslöst.
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        timedOut = true
        val hadJobs = jobs.isNotEmpty()
        jobs.values.toList().forEach { it.cancel() }
        if (hadJobs) notifyTimeout()
        scope.launch {
            delay(TIMEOUT_WATCHDOG_MS)
            ServiceCompat.stopForeground(this@RecordingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }
        if (!hadJobs) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }
    }

    private fun notifyTimeout() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        buildNotification() // stellt sicher, dass der Kanal existiert
        manager.notify(
            TIMEOUT_NOTIFICATION_ID,
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.presence_video_online)
                .setContentTitle(getString(R.string.recording_timeout_title))
                .setContentText(getString(R.string.recording_timeout_text))
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun launchRecording(request: RecordingRequest) {
        scope.launch {
            val recording = store.create(request)
            titles[recording.id] = recording.title
            controller.onStarted(request.channelId, recording.id)
            jobs[recording.id] = coroutineContext[Job]!!
            startInForeground()
            var container = RecordedContainer.TS
            var status = RecordingStatus.COMPLETED
            var error: String? = null
            try {
                BufferedOutputStream(FileOutputStream(store.mediaFile(recording)), BUFFER_SIZE).use { output ->
                    recorder.record(
                        request = request,
                        output = output,
                        onContainer = { container = it },
                        onBytes = { store.reportProgress(recording.id, it) },
                    )
                }
            } catch (e: CancellationException) {
                // Vom Nutzer gestoppt: Aufgenommenes behalten.
            } catch (e: ProtectedStreamException) {
                status = RecordingStatus.PROTECTED
            } catch (e: Exception) {
                status = RecordingStatus.FAILED // finish() macht daraus COMPLETED, falls schon Daten vorliegen
                error = e.message?.take(MAX_ERROR_LENGTH) ?: e::class.java.simpleName
            } finally {
                withContext(NonCancellable) {
                    val finalStatus = if (status == RecordingStatus.FAILED && store.mediaFile(recording).length() > 0) {
                        RecordingStatus.COMPLETED
                    } else {
                        status
                    }
                    // Eigene Fehlerursachen (z. B. geschützter Stream) haben Vorrang vor dem Timeout-Hinweis.
                    val finalError = error ?: if (timedOut) getString(R.string.recording_timeout_text) else null
                    store.finish(recording, finalStatus, container, finalError)
                    controller.onFinished(request.channelId, recording.id)
                    jobs.remove(recording.id)
                    titles.remove(recording.id)
                    stopIfIdle()
                }
            }
        }
    }

    private fun stopIfIdle() {
        if (jobs.isEmpty()) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            startInForeground()
        }
    }

    private fun startInForeground() {
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager?.getNotificationChannel(CHANNEL_ID) == null) {
            manager?.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, getString(R.string.recording_channel_name), NotificationManager.IMPORTANCE_LOW).apply {
                    description = getString(R.string.recording_channel_description)
                },
            )
        }
        val stopAll = PendingIntent.getService(
            this, 0, Intent(this, RecordingService::class.java).setAction(ACTION_STOP_ALL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = titles.values.joinToString(", ").ifEmpty { getString(R.string.recording_preparing) }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle(resources.getQuantityString(R.plurals.recording_active, titles.size.coerceAtLeast(1), titles.size.coerceAtLeast(1)))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .addAction(0, getString(R.string.recording_stop_all), stopAll)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_START = "com.c0replayer.recording.START"
        private const val ACTION_STOP = "com.c0replayer.recording.STOP"
        private const val ACTION_STOP_ALL = "com.c0replayer.recording.STOP_ALL"
        private const val EXTRA_ID = "id"
        private const val EXTRA_CHANNEL = "channel"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_URL = "url"
        private const val EXTRA_USER_AGENT = "ua"
        private const val EXTRA_REFERRER = "referrer"
        private const val EXTRA_END = "end"
        private const val CHANNEL_ID = "c0re_recordings"
        private const val NOTIFICATION_ID = 4301
        private const val TIMEOUT_NOTIFICATION_ID = 4302
        private const val TIMEOUT_WATCHDOG_MS = 3_000L
        private const val BUFFER_SIZE = 256 * 1024
        private const val MAX_ERROR_LENGTH = 200

        fun startIntent(context: Context, request: RecordingRequest): Intent =
            Intent(context, RecordingService::class.java).setAction(ACTION_START)
                .putExtra(EXTRA_CHANNEL, request.channelId)
                .putExtra(EXTRA_TITLE, request.title)
                .putExtra(EXTRA_URL, request.url)
                .putExtra(EXTRA_USER_AGENT, request.userAgent)
                .putExtra(EXTRA_REFERRER, request.referrer)
                .putExtra(EXTRA_END, request.endAtMs)

        fun stopIntent(context: Context, recordingId: String): Intent =
            Intent(context, RecordingService::class.java).setAction(ACTION_STOP).putExtra(EXTRA_ID, recordingId)

        private fun requestFrom(intent: Intent): RecordingRequest? {
            val url = intent.getStringExtra(EXTRA_URL)?.takeIf { it.isNotBlank() } ?: return null
            return RecordingRequest(
                channelId = intent.getLongExtra(EXTRA_CHANNEL, 0),
                title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                url = url,
                userAgent = intent.getStringExtra(EXTRA_USER_AGENT),
                referrer = intent.getStringExtra(EXTRA_REFERRER),
                endAtMs = intent.getLongExtra(EXTRA_END, 0),
            )
        }
    }
}
