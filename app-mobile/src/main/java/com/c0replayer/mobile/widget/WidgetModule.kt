package com.c0replayer.mobile.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.c0replayer.core.common.dispatchers.ApplicationScope
import com.c0replayer.core.model.WidgetUpdater
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope

@Module
@InstallIn(SingletonComponent::class)
object WidgetModule {
    @Provides
    @Singleton
    fun provideWidgetUpdater(
        @ApplicationContext context: Context,
        @ApplicationScope scope: CoroutineScope,
    ): WidgetUpdater = DebouncedWidgetUpdater(scope) { FavoritesWidget().updateAll(context) }
}
