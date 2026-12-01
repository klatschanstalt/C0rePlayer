package com.c0replayer.feature.livetv.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.c0replayer.core.common.time.LocalizedTimeFormat
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.feature.livetv.R
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

/** Zugriff auf Präferenzen ohne eigene Worker-Factory (der Worker wird per Reflexion erzeugt). */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun preferences(): UserPreferencesRepository
}

/** Zeigt die Erinnerung als Benachrichtigung; Tippen startet direkt den Sender. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val programId = inputData.getLong(KEY_PROGRAM_ID, 0)
        val channelId = inputData.getLong(KEY_CHANNEL_ID, 0)
        val title = inputData.getString(KEY_TITLE) ?: return Result.failure()
        val channelName = inputData.getString(KEY_CHANNEL_NAME).orEmpty()
        val start = inputData.getLong(KEY_START, 0)

        // Einstellung „Sendungs-Erinnerungen“ aus: geplante Erinnerungen laufen still ab (keine Benachrichtigung).
        val enabled = runCatching {
            EntryPointAccessors.fromApplication(applicationContext, ReminderEntryPoint::class.java)
                .preferences().preferences.first().remindersEnabled
        }.getOrDefault(true)
        if (!enabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }
        ensureChannel(applicationContext)

        val launch = applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName)?.apply {
            action = ACTION_PLAY_CHANNEL
            putExtra(EXTRA_CHANNEL_ID, channelId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = launch?.let {
            PendingIntent.getActivity(applicationContext, programId.toInt(), it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val locale = applicationContext.resources.configuration.locales[0]
        val time = LocalizedTimeFormat.format(LocalizedTimeFormat.time(locale), start)
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText("$time · $channelName")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        // Android 13+: ohne POST_NOTIFICATIONS verwirft das System die Benachrichtigung; explizit prüfen statt
        // die Lint-Warnung zu unterdrücken. Die Erinnerung gilt dann als erledigt (kein Retry-Spam).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }
        NotificationManagerCompat.from(applicationContext).notify(programId.toInt(), notification)
        return Result.success()
    }

    companion object {
        const val KEY_PROGRAM_ID = "programId"
        const val KEY_CHANNEL_ID = "channelId"
        const val KEY_TITLE = "title"
        const val KEY_CHANNEL_NAME = "channelName"
        const val KEY_START = "start"
        const val CHANNEL_ID = "c0re_reminders"
        const val ACTION_PLAY_CHANNEL = "com.c0replayer.action.PLAY_CHANNEL"
        const val EXTRA_CHANNEL_ID = "com.c0replayer.extra.CHANNEL_ID"

        /**
         * Legt den Benachrichtigungskanal an bzw. aktualisiert Name und Beschreibung in der aktuellen Sprache
         * (`createNotificationChannel` ändert bei bestehenden Kanälen nur Texte, nicht die vom Nutzer gewählte Wichtigkeit).
         */
        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.livetv_reminder_channel_name), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = context.getString(R.string.livetv_reminder_channel_description)
                },
            )
        }
    }
}
