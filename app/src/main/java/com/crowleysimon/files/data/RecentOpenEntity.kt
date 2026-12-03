package com.crowleysimon.files.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_opens")
data class RecentOpenEntity(
    @PrimaryKey val path: String,
    @ColumnInfo(name = "opened_at") val openedAt: Long,
)
