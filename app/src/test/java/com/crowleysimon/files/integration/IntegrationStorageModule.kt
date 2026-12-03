package com.crowleysimon.files.integration

import com.crowleysimon.files.data.MediaStoreRecentSource
import com.crowleysimon.files.data.StorageAccess
import com.crowleysimon.files.data.StorageLocations
import com.crowleysimon.files.di.StorageModule
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton

/**
 * Replaces only the platform storage bindings. Room and DataStore stay on their
 * production implementations, so these tests exercise the real persistence graph.
 */
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [StorageModule::class],
)
@Module
object IntegrationStorageModule {
    @Provides
    @Singleton
    fun provideStorageLocations(): StorageLocations = IntegrationEnvironment.storageLocations

    @Provides
    @Singleton
    fun provideStorageAccess(): StorageAccess = IntegrationEnvironment.storageAccess

    @Provides
    @Singleton
    fun provideRecentMedia(): MediaStoreRecentSource = IntegrationEnvironment.mediaStore
}
