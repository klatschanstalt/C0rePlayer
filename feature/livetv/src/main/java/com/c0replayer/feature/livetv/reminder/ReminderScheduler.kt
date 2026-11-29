package com.c0replayer.feature.livetv.reminder

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.c0replayer.core.common.time.Clock
import com.c0replayer.core.database.repository.ReminderRepository
import com.c0replayer.core.datastore.UserPreferencesRepository
import com.c0replayer.core.model.Channel
import com.c0replayer.core.model.EpgProgram
import com.c0replayer.core.model.Reminder
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/** Plant Push-Erinnerungen für kommende Sendungen über WorkManager (überlebt Neustarts der App). */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ReminderRepository,
    private val preferences: UserPreferencesRepository,
    private val clock: Clock,
) {
    private val workManager get() = WorkManager.getInstance(context)

    /** @return `true`, wenn eine Erinnerung gesetzt wurde, `false`, wenn sie entfernt wurde. */
    suspend fun toggle(channel: Channel, program: EpgProgram): Boolean {
        if (repository.get(program.id) != null) {
            cancel(program.id)
            return false
        }
        schedule(channel, program)
        return true
    }

    suspend fun schedule(channel: Channel, program: EpgProgram) {
        val leadMinutes = preferences.preferences.first().reminderLeadMinutes
        val triggerAt = program.startMs - TimeUnit.MINUTES.toMillis(leadMinutes.toLong())
        val delay = (triggerAt - clock.nowMs()).coerceAtLeast(0)
        repository.add(
            Reminder(programId = program.id, channelId = channel.id, title = program.title, channelName = channel.name, startMs = program.startMs),
        )
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                Data.Builder()
                    .putLong(ReminderWorker.KEY_PROGRAM_ID, program.id)
                    .putLong(ReminderWorker.KEY_CHANNEL_ID, channel.id)
                    .putString(ReminderWorker.KEY_TITLE, program.title)
                    .putString(ReminderWorker.KEY_CHANNEL_NAME, channel.name)
                    .putLong(ReminderWorker.KEY_START, program.startMs)
                    .build(),
            )
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork(workName(program.id), ExistingWorkPolicy.REPLACE, request)
    }

    suspend fun cancel(programId: Long) {
        workManager.cancelUniqueWork(workName(programId))
        repository.remove(programId)
    }

    companion object {
        const val TAG = "c0re-reminder"
        fun workName(programId: Long) = "reminder-$programId"
    }
}
