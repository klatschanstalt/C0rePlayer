package com.c0replayer.feature.settings.di

import com.c0replayer.core.model.ContentResolver
import com.c0replayer.feature.settings.sync.SourceContentResolver
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsModule {
    @Binds
    abstract fun bindContentResolver(impl: SourceContentResolver): ContentResolver
}
