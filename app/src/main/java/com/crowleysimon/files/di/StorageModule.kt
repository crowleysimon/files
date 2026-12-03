package com.crowleysimon.files.di

import com.crowleysimon.files.data.AndroidMediaStoreRecentSource
import com.crowleysimon.files.data.AndroidStorageAccess
import com.crowleysimon.files.data.AndroidStorageLocations
import com.crowleysimon.files.data.MediaStoreRecentSource
import com.crowleysimon.files.data.StorageAccess
import com.crowleysimon.files.data.StorageLocations
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class StorageModule {
    @Binds
    @Singleton
    abstract fun bindStorageLocations(implementation: AndroidStorageLocations): StorageLocations

    @Binds
    @Singleton
    abstract fun bindStorageAccess(implementation: AndroidStorageAccess): StorageAccess

    @Binds
    @Singleton
    abstract fun bindRecentMedia(implementation: AndroidMediaStoreRecentSource): MediaStoreRecentSource
}
