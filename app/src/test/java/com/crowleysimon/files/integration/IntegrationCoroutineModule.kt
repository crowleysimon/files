package com.crowleysimon.files.integration

import com.crowleysimon.files.di.AppModule
import com.crowleysimon.files.di.ApplicationScope
import com.crowleysimon.files.di.IoDispatcher
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.time.Clock
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** One immediate scheduler for Compose, Room-backed work, and operation workers. */
@TestInstallIn(components = [SingletonComponent::class], replaces = [AppModule::class])
@Module
object IntegrationCoroutineModule {
    @Provides
    @Singleton
    fun provideClock(): Clock = Clock.systemUTC()

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.Unconfined
}
