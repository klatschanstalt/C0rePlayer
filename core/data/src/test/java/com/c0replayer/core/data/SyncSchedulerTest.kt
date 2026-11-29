package com.c0replayer.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.c0replayer.core.data.sync.SyncScheduler
import com.c0replayer.core.datastore.SyncInterval
import com.google.common.truth.Truth.assertThat
import java.util.concurrent.TimeUnit
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SyncSchedulerTest {
    private lateinit var context: Context
    private lateinit var scheduler: SyncScheduler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        scheduler = SyncScheduler(context)
    }

    private fun periodic(): List<WorkInfo> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(SyncScheduler.PERIODIC_WORK).get()

    @Test
    fun schedulesPeriodicWorkWithNetworkConstraint() {
        scheduler.apply(SyncInterval.H6, wifiOnly = false)
        val info = periodic().single()
        assertThat(info.state).isEqualTo(WorkInfo.State.ENQUEUED)
        assertThat(info.periodicityInfo!!.repeatIntervalMillis).isEqualTo(TimeUnit.HOURS.toMillis(6))
        assertThat(info.constraints.requiredNetworkType).isEqualTo(NetworkType.CONNECTED)
        assertThat(info.tags).contains(SyncScheduler.TAG)
    }

    @Test
    fun updatePolicy_changesIntervalAndWifiConstraintInPlace() {
        scheduler.apply(SyncInterval.H12, wifiOnly = false)
        val firstId = periodic().single().id

        scheduler.apply(SyncInterval.H24, wifiOnly = true)
        val updated = periodic().single()
        assertThat(updated.id).isEqualTo(firstId) // UPDATE behält die Arbeit bei, statt sie neu anzulegen
        assertThat(updated.periodicityInfo!!.repeatIntervalMillis).isEqualTo(TimeUnit.HOURS.toMillis(24))
        assertThat(updated.constraints.requiredNetworkType).isEqualTo(NetworkType.UNMETERED)
    }

    @Test
    fun off_cancelsPeriodicWork() {
        scheduler.apply(SyncInterval.H12, wifiOnly = false)
        scheduler.apply(SyncInterval.OFF, wifiOnly = false)
        assertThat(periodic().all { it.state == WorkInfo.State.CANCELLED }).isTrue()
    }

    @Test
    fun runNow_enqueuesOneTimeWorkForSource() {
        scheduler.runNow(sourceId = 42)
        val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(SyncScheduler.ONE_TIME_PREFIX + 42).get()
        assertThat(infos).hasSize(1)
        assertThat(infos.single().constraints.requiredNetworkType).isEqualTo(NetworkType.CONNECTED)
    }
}
