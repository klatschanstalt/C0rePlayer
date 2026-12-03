package com.c0replayer.desktop.app

import com.c0replayer.core.data.backup.BackupManager
import com.c0replayer.core.data.backup.FileRestoreSnapshotStore
import com.c0replayer.core.data.backup.SourceResync
import com.c0replayer.core.data.storage.AppFilesDir

/** Desktop-Verdrahtung des gemeinsamen [BackupManager] (Android: Hilt `BackupModule`). */
object DesktopBackup {
    fun create(graph: AppGraph): BackupManager {
        val resync = object : SourceResync {
            override suspend fun resync(sourceId: Long): Boolean = graph.sync.sync(sourceId)
        }
        val snapshots = FileRestoreSnapshotStore(AppFilesDir { graph.dataDir }, graph.secureStorage)
        return BackupManager(graph.database.backupDao(), graph.secureStorage, graph.preferences, resync, snapshots, graph.clock)
    }
}
