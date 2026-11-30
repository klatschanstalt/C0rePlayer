package com.c0replayer.core.database.di

import android.content.Context
import com.c0replayer.core.database.C0reDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun providesDatabase(@ApplicationContext context: Context): C0reDatabase = C0reDatabase.build(context)

    @Provides fun sourceDao(db: C0reDatabase) = db.sourceDao()
    @Provides fun categoryDao(db: C0reDatabase) = db.categoryDao()
    @Provides fun channelDao(db: C0reDatabase) = db.channelDao()
    @Provides fun epgDao(db: C0reDatabase) = db.epgDao()
    @Provides fun vodDao(db: C0reDatabase) = db.vodDao()
    @Provides fun watchProgressDao(db: C0reDatabase) = db.watchProgressDao()
    @Provides fun reminderDao(db: C0reDatabase) = db.reminderDao()
    @Provides fun downloadDao(db: C0reDatabase) = db.downloadDao()
    @Provides fun searchDao(db: C0reDatabase) = db.searchDao()
    @Provides fun profileDao(db: C0reDatabase) = db.profileDao()
    @Provides fun backupDao(db: C0reDatabase) = db.backupDao()
    @Provides fun favoriteDao(db: C0reDatabase) = db.favoriteDao()
}
