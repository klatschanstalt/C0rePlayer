package com.c0replayer.core.data.di

import com.c0replayer.core.data.source.ActiveSourceRepository
import com.c0replayer.core.database.repository.ActiveSourceIdSource
import com.c0replayer.core.data.profile.ProfileRepositoryActiveIdSource
import com.c0replayer.core.data.storage.AndroidAppFilesDir
import com.c0replayer.core.data.storage.AppFilesDir
import com.c0replayer.core.data.sync.AndroidLocalContentOpener
import com.c0replayer.core.data.sync.LocalContentOpener
import com.c0replayer.core.data.sync.SourceContentResolver
import com.c0replayer.core.database.repository.ActiveProfileIdSource
import com.c0replayer.core.data.trakt.TraktScrobbler
import com.c0replayer.core.model.ContentResolver
import com.c0replayer.core.model.PlaybackTracker
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds
    abstract fun bindContentResolver(impl: SourceContentResolver): ContentResolver

    @Binds
    abstract fun bindPlaybackTracker(impl: TraktScrobbler): PlaybackTracker

    @Binds
    abstract fun bindActiveProfileIdSource(impl: ProfileRepositoryActiveIdSource): ActiveProfileIdSource

    @Binds
    abstract fun bindActiveSourceIdSource(impl: ActiveSourceRepository): ActiveSourceIdSource

    @Binds
    abstract fun bindLocalContentOpener(impl: AndroidLocalContentOpener): LocalContentOpener

    @Binds
    abstract fun bindAppFilesDir(impl: AndroidAppFilesDir): AppFilesDir
}
