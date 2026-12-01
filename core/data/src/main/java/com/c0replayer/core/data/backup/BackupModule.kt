package com.c0replayer.core.data.backup

import com.c0replayer.core.data.sync.SourceSyncRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BackupBindingsModule {
    @Binds
    abstract fun bindsRestoreSnapshotStore(impl: FileRestoreSnapshotStore): RestoreSnapshotStore
}

@Module
@InstallIn(SingletonComponent::class)
object BackupModule {
    @Provides
    @Singleton
    fun providesSourceResync(repository: SourceSyncRepository): SourceResync = object : SourceResync {
        override suspend fun resync(sourceId: Long): Boolean = repository.sync(sourceId)
    }
}
