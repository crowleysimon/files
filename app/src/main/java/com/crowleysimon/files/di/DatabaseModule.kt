package com.crowleysimon.files.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.crowleysimon.files.data.FilesDatabase
import com.crowleysimon.files.data.OperationDao
import com.crowleysimon.files.data.RecentOpenDao
import com.crowleysimon.files.data.SelectionDao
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
        Room.databaseBuilder(context, FilesDatabase::class.java, "files.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()

    @Provides
    fun provideRecentOpenDao(database: FilesDatabase): RecentOpenDao = database.recentOpenDao()

    @Provides
    fun provideOperationDao(database: FilesDatabase): OperationDao = database.operationDao()

    @Provides
    fun provideSelectionDao(database: FilesDatabase): SelectionDao = database.selectionDao()

    internal val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // A missing inventory can never authorize recursive recovery cleanup.
            db.execSQL("ALTER TABLE `file_operation_entries` ADD COLUMN `cleanupManifest` TEXT")
        }
    }

    internal val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recent_opens_opened_at` ON `recent_opens` (`opened_at` DESC)")
            db.execSQL("""CREATE TABLE IF NOT EXISTS `file_operations` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `destination` TEXT, `createdAt` INTEGER NOT NULL, `state` TEXT NOT NULL, `cancelRequested` INTEGER NOT NULL, PRIMARY KEY(`id`))""")
            db.execSQL("""CREATE TABLE IF NOT EXISTS `file_operation_entries` (`operation_id` TEXT NOT NULL, `ordinal` INTEGER NOT NULL, `source` TEXT NOT NULL, `target` TEXT, `stage` TEXT, `directory` INTEGER NOT NULL, `identity` TEXT NOT NULL, `state` TEXT NOT NULL, `error` TEXT, `committedIdentity` TEXT, PRIMARY KEY(`operation_id`, `ordinal`))""")
            db.execSQL("""CREATE TABLE IF NOT EXISTS `selection_payloads` (`id` TEXT NOT NULL, `paths` TEXT NOT NULL, PRIMARY KEY(`id`))""")
        }
    }
}
