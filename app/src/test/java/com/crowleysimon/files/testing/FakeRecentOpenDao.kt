package com.crowleysimon.files.testing

import com.crowleysimon.files.data.RecentOpenDao
import com.crowleysimon.files.data.RecentOpenEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory DAO for repository and flow tests; SQL itself is covered by Room tests. */
class FakeRecentOpenDao : RecentOpenDao {
    val rows = mutableListOf<RecentOpenEntity>()
    private val state = MutableStateFlow<List<RecentOpenEntity>>(emptyList())

    override suspend fun upsert(entity: RecentOpenEntity) = upsertAll(listOf(entity))

    override suspend fun upsertAll(entities: List<RecentOpenEntity>) {
        entities.forEach { entity ->
            rows.removeAll { it.path == entity.path }
            rows += entity
        }
        prune()
        publish()
    }

    override fun allFlow(): Flow<List<RecentOpenEntity>> = state
    override suspend fun all(): List<RecentOpenEntity> = sorted()
    override suspend fun recent(limit: Int, offset: Int): List<RecentOpenEntity> = sorted().drop(offset).take(limit)
    override suspend fun top(limit: Int): List<RecentOpenEntity> = recent(limit, 0)
    override suspend fun pathsForCleanup(limit: Int): List<String> = top(limit).map { it.path }
    override suspend fun deletePaths(paths: Collection<String>) { rows.removeAll { it.path in paths }; publish() }
    override suspend fun prune(maxRows: Int) { sorted().drop(maxRows).forEach { rows.remove(it) } }

    override suspend fun delete(path: String) { rows.removeAll { it.path == path }; publish() }

    override suspend fun rename(oldPath: String, newPath: String) {
        val existing = rows.firstOrNull { it.path == oldPath } ?: return
        rows.removeAll { it.path == oldPath || it.path == newPath }
        rows += existing.copy(path = newPath)
        publish()
    }

    override suspend fun moveUnder(oldPrefix: String, newPrefix: String) {
        val moved = rows.filter { it.path == oldPrefix || it.path.startsWith("$oldPrefix/") }
            .map { it.copy(path = newPrefix + it.path.removePrefix(oldPrefix)) }
        rows.removeAll { it.path == oldPrefix || it.path.startsWith("$oldPrefix/") }
        rows += moved
        publish()
    }

    override suspend fun deleteUnder(prefix: String) {
        rows.removeAll { it.path == prefix || it.path.startsWith("$prefix/") }
        publish()
    }

    override suspend fun clear() { rows.clear(); publish() }

    private fun sorted() = rows.sortedByDescending(RecentOpenEntity::openedAt)
    private fun publish() { state.value = sorted() }
}
