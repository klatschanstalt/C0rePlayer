package com.c0replayer.mobile.network

import com.c0replayer.core.network.di.HttpDebugLogging
import com.c0replayer.mobile.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Redigiertes HTTP-Logging nur in Debug-Builds (`:core:network` ist plattformunabhängig und kennt kein BuildConfig). */
@Module
@InstallIn(SingletonComponent::class)
object HttpLoggingModule {
    @Provides
    @HttpDebugLogging
    fun provideHttpDebugLogging(): Boolean = BuildConfig.DEBUG
}
