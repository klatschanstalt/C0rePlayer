package com.c0replayer.mobile

import com.c0replayer.feature.settings.update.AppBuildInfo
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Reicht die Version (BuildConfig) an den In-App-Updater in :feature:settings durch. */
@Module
@InstallIn(SingletonComponent::class)
object AppBuildInfoModule {
    @Provides
    fun provideAppBuildInfo(): AppBuildInfo = object : AppBuildInfo {
        override val versionName: String = BuildConfig.VERSION_NAME
    }
}
