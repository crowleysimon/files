package com.crowleysimon.files.testing

import com.crowleysimon.files.data.RecentOpenEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Small shared fixture matching the indexed, batched recent-history contract. */
open class InMemoryRecentDao : com.crowleysimon.files.data.RecentOpenDao {
    private val state = MutableStateFlow<List<RecentOpenEntity>>(emptyList())
    var rows: List<RecentOpenEntity>
        get() = state.value
        set(value) { state.value = value.sortedByDescending(RecentOpenEntity::openedAt) }
    override suspend fun upsert(entity: RecentOpenEntity) = upsertAll(listOf(entity))
    override suspend fun upsertAll(entities: List<RecentOpenEntity>) {
        rows = (rows.filterNot { old -> entities.any { it.path == old.path } } + entities)
        prune()
    }
    override fun allFlow(): Flow<List<RecentOpenEntity>> = state
    override suspend fun all(): List<RecentOpenEntity> = rows
    override suspend fun recent(limit: Int, offset: Int): List<RecentOpenEntity> = rows.drop(offset).take(limit)
    override suspend fun top(limit: Int): List<RecentOpenEntity> = rows.take(limit)
    override suspend fun pathsForCleanup(limit: Int): List<String> = rows.take(limit).map { it.path }
    override suspend fun deletePaths(paths: Collection<String>) { rows = rows.filterNot { it.path in paths } }
    override suspend fun prune(maxRows: Int) { rows = rows.take(maxRows) }
    override suspend fun delete(path: String) { rows = rows.filterNot { it.path == path } }
    override suspend fun rename(oldPath: String, newPath: String) {
        val existing = rows.firstOrNull { it.path == oldPath } ?: return
        rows = rows.filterNot { it.path == oldPath || it.path == newPath } + existing.copy(path = newPath)
    }
    override suspend fun moveUnder(oldPrefix: String, newPrefix: String) {
        rows = rows.map { if (it.path == oldPrefix || it.path.startsWith("$oldPrefix/")) it.copy(path = newPrefix + it.path.removePrefix(oldPrefix)) else it }
    }
    override suspend fun deleteUnder(prefix: String) { rows = rows.filterNot { it.path == prefix || it.path.startsWith("$prefix/") } }
    override suspend fun clear() { rows = emptyList() }
}
