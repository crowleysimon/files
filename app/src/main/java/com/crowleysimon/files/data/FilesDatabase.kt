package com.crowleysimon.files.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [RecentOpenEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class FilesDatabase : RoomDatabase() {
    abstract fun recentOpenDao(): RecentOpenDao
}
