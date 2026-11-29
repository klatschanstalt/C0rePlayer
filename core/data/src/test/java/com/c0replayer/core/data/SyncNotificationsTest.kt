package com.c0replayer.core.data

import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.test.core.app.ApplicationProvider
import com.c0replayer.core.data.sync.SyncNotifications
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SyncNotificationsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun foregroundInfo_usesDataSyncTypeAndLowImportanceChannel() {
        val info = SyncNotifications.foregroundInfo(context)

        assertThat(info.notificationId).isEqualTo(SyncNotifications.NOTIFICATION_ID)
        assertThat(info.foregroundServiceType).isEqualTo(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        assertThat(info.notification.channelId).isEqualTo(SyncNotifications.CHANNEL_ID)

        val channel = context.getSystemService(NotificationManager::class.java).getNotificationChannel(SyncNotifications.CHANNEL_ID)
        assertThat(channel).isNotNull()
        assertThat(channel.importance).isEqualTo(NotificationManager.IMPORTANCE_LOW)
        assertThat(channel.name.toString()).isEqualTo(context.getString(R.string.sync_channel_name))
    }
}
