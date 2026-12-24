package com.crowleysimon.files.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentOpenDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentOpenEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<RecentOpenEntity>)

    @Transaction
    suspend fun upsertBatch(entities: List<RecentOpenEntity>, maxRows: Int = MAX_RECENT_ROWS) {
        upsertAll(entities.distinctBy(RecentOpenEntity::path))
        prune(maxRows)
    }

    @Query("SELECT * FROM recent_opens ORDER BY opened_at DESC")
    fun allFlow(): Flow<List<RecentOpenEntity>>

    @Query("SELECT * FROM recent_opens ORDER BY opened_at DESC LIMIT :limit OFFSET :offset")
    suspend fun recent(limit: Int, offset: Int): List<RecentOpenEntity>

    @Query("SELECT * FROM recent_opens ORDER BY opened_at DESC LIMIT :limit")
    suspend fun top(limit: Int): List<RecentOpenEntity>

    @Query("SELECT * FROM recent_opens ORDER BY opened_at DESC")
    suspend fun all(): List<RecentOpenEntity> = recent(MAX_RECENT_ROWS, 0)

    @Query("DELETE FROM recent_opens WHERE path = :path")
    suspend fun delete(path: String)

    @Query("UPDATE OR REPLACE recent_opens SET path = :newPath WHERE path = :oldPath")
    suspend fun rename(oldPath: String, newPath: String)

    @Query("UPDATE OR REPLACE recent_opens SET path = :newPrefix || substr(path, length(:oldPrefix) + 1) " +
        "WHERE path = :oldPrefix OR substr(path, 1, length(:oldPrefix) + 1) = :oldPrefix || '/'")
    suspend fun moveUnder(oldPrefix: String, newPrefix: String)

    @Query("DELETE FROM recent_opens WHERE path = :prefix OR substr(path, 1, length(:prefix) + 1) = :prefix || '/'")
    suspend fun deleteUnder(prefix: String)

    @Query("SELECT path FROM recent_opens ORDER BY opened_at DESC LIMIT :limit")
    suspend fun pathsForCleanup(limit: Int = MAX_RECENT_ROWS): List<String>

    @Query("DELETE FROM recent_opens WHERE path IN (:paths)")
    suspend fun deletePaths(paths: Collection<String>)

    @Query("DELETE FROM recent_opens WHERE rowid NOT IN (SELECT rowid FROM recent_opens ORDER BY opened_at DESC LIMIT :maxRows)")
    suspend fun prune(maxRows: Int = MAX_RECENT_ROWS)

    @Query("DELETE FROM recent_opens")
    suspend fun clear()

    companion object { const val MAX_RECENT_ROWS = 2_000 }
}
