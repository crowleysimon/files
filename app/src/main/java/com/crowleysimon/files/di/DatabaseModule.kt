package com.crowleysimon.files.di

import android.content.Context
import androidx.room.Room
import com.crowleysimon.files.data.FilesDatabase
import com.crowleysimon.files.data.RecentOpenDao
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
    fun provideDatabase(@ApplicationContext context: Context): FilesDatabase =
        Room.databaseBuilder(context, FilesDatabase::class.java, "files.db").build()

    @Provides
    fun provideRecentOpenDao(database: FilesDatabase): RecentOpenDao = database.recentOpenDao()
}
