package com.reda.kickflow.di

import android.content.Context
import androidx.room.Room
import com.reda.kickflow.data.local.FollowDao
import com.reda.kickflow.data.local.KickFlowDatabase
import com.reda.kickflow.data.local.LibraryDao
import com.reda.kickflow.data.local.MIGRATION_1_2
import com.reda.kickflow.data.local.MIGRATION_2_3
import com.reda.kickflow.data.local.OfflineChatDao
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
    fun provideDatabase(@ApplicationContext context: Context): KickFlowDatabase =
        Room.databaseBuilder(context, KickFlowDatabase::class.java, "kickflow.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()

    @Provides
    fun provideFollowDao(database: KickFlowDatabase): FollowDao = database.followDao()

    @Provides
    fun provideLibraryDao(database: KickFlowDatabase): LibraryDao = database.libraryDao()

    @Provides
    fun provideOfflineChatDao(database: KickFlowDatabase): OfflineChatDao = database.offlineChatDao()
}
