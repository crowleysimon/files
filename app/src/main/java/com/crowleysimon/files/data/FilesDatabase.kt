package com.crowleysimon.files.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [RecentOpenEntity::class, OperationEntity::class, OperationEntryEntity::class, SelectionEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class FilesDatabase : RoomDatabase() {
    abstract fun recentOpenDao(): RecentOpenDao
    abstract fun operationDao(): OperationDao
    abstract fun selectionDao(): SelectionDao
}
