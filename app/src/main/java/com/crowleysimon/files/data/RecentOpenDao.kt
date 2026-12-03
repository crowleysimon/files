package com.crowleysimon.files.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentOpenDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentOpenEntity)

    @Query("SELECT * FROM recent_opens ORDER BY opened_at DESC")
    fun allFlow(): Flow<List<RecentOpenEntity>>

    @Query("SELECT * FROM recent_opens ORDER BY opened_at DESC")
    suspend fun all(): List<RecentOpenEntity>

    @Query("DELETE FROM recent_opens WHERE path = :path")
    suspend fun delete(path: String)

    @Query("UPDATE OR REPLACE recent_opens SET path = :newPath WHERE path = :oldPath")
    suspend fun rename(oldPath: String, newPath: String)

    @Query(
        "UPDATE OR REPLACE recent_opens " +
            "SET path = :newPrefix || substr(path, length(:oldPrefix) + 1) " +
            "WHERE path = :oldPrefix OR substr(path, 1, length(:oldPrefix) + 1) = :oldPrefix || '/'",
    )
    suspend fun moveUnder(oldPrefix: String, newPrefix: String)

    @Query(
        "DELETE FROM recent_opens " +
            "WHERE path = :prefix OR substr(path, 1, length(:prefix) + 1) = :prefix || '/'",
    )
    suspend fun deleteUnder(prefix: String)

    @Query("DELETE FROM recent_opens")
    suspend fun clear()
}
