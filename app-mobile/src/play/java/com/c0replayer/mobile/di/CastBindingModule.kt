package com.c0replayer.mobile.di

import androidx.media3.common.util.UnstableApi
import com.c0replayer.core.cast.CastManager
import com.c0replayer.core.player.cast.CastController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Variante `play`: Cast über Google Cast (`:core:cast`). */
@Module
@InstallIn(SingletonComponent::class)
@androidx.annotation.OptIn(UnstableApi::class)
abstract class CastBindingModule {
    @Binds
    abstract fun bindCastController(impl: CastManager): CastController
}
