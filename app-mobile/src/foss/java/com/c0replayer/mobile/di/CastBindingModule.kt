package com.c0replayer.mobile.di

import com.c0replayer.core.player.cast.CastController
import com.c0replayer.core.player.cast.NoOpCastController
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Variante `foss`: kein Cast, keine Google-Play-Dienste. */
@Module
@InstallIn(SingletonComponent::class)
object CastBindingModule {
    @Provides
    fun provideCastController(): CastController = NoOpCastController
}
