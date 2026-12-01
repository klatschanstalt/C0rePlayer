package com.c0replayer.core.database.repository

import com.c0replayer.core.database.dao.ReminderDao
import com.c0replayer.core.database.dao.SourceDao
import com.c0replayer.core.database.entity.asEntity
import com.c0replayer.core.database.entity.asModel
import com.c0replayer.core.model.Reminder
import com.c0replayer.core.model.SourceConfig
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class SourceRepository @Inject constructor(private val sourceDao: SourceDao) {
    fun sources(): Flow<List<SourceConfig>> = sourceDao.observeAll().map { list -> list.map { it.asModel() } }
    suspend fun enabledSources(): List<SourceConfig> = sourceDao.getEnabled().map { it.asModel() }
    suspend fun allOnce(): List<SourceConfig> = sourceDao.getAll().map { it.asModel() }
    suspend fun get(id: Long): SourceConfig? = sourceDao.getById(id)?.asModel()
    suspend fun add(source: SourceConfig): Long = sourceDao.insert(source.copy(id = 0).asEntity())
    suspend fun update(source: SourceConfig) = sourceDao.update(source.asEntity())
    suspend fun delete(id: Long) = sourceDao.delete(id)
    suspend fun markSynced(id: Long, timestamp: Long) = sourceDao.updateLastSynced(id, timestamp)
}

@Singleton
class ReminderRepository @Inject constructor(private val reminderDao: ReminderDao) {
    fun upcoming(fromMs: Long): Flow<List<Reminder>> = reminderDao.observeUpcoming(fromMs).map { list -> list.map { it.asModel() } }
    fun programIdsWithReminder(): Flow<Set<Long>> = reminderDao.observeProgramIds().map { it.toSet() }
    suspend fun add(reminder: Reminder): Long = reminderDao.insert(reminder.asEntity())
    suspend fun get(programId: Long): Reminder? = reminderDao.getByProgram(programId)?.asModel()
    suspend fun remove(programId: Long) = reminderDao.deleteByProgram(programId)
    suspend fun prune(beforeMs: Long) = reminderDao.deleteOlderThan(beforeMs)
}
