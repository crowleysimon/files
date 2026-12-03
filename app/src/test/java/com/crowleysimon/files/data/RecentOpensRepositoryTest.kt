package com.crowleysimon.files.data

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecentOpensRepositoryTest {
    private val dao = FakeRecentOpenDao()
    private val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun backgroundRecordUsesTheClockAndDeduplicates() = runTest {
        val repository = RecentOpensRepository(dao, clock, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

        repository.recordInBackground(listOf("/a", "/b", "/a"))

        assertEquals(listOf("/a", "/b"), dao.rows.map { it.path }.sorted())
        assertEquals(clock.millis(), dao.rows.first().openedAt)
    }

    @Test
    fun renameMoveAndForgetKeepHistoryConsistent() = runTest {
        val repository = RecentOpensRepository(dao, clock, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        val at = clock.millis()
        repository.recordNow(listOf("/root/file.txt", "/root/folder/a.txt"), at)

        repository.rename("/root/file.txt", "/root/new.txt")
        repository.move("/root/folder", "/root/moved")
        repository.forget(listOf("/root/moved/a.txt"))

        assertEquals(listOf("/root/new.txt"), dao.rows.map { it.path })
    }

    private class FakeRecentOpenDao : RecentOpenDao {
        val rows = mutableListOf<RecentOpenEntity>()
        private val state = MutableStateFlow<List<RecentOpenEntity>>(emptyList())

        override suspend fun upsert(entity: RecentOpenEntity) {
            rows.removeAll { it.path == entity.path }
            rows += entity
            state.value = rows.toList()
        }

        override fun allFlow(): Flow<List<RecentOpenEntity>> = state.map { it.sortedByDescending(RecentOpenEntity::openedAt) }

        override suspend fun all(): List<RecentOpenEntity> = rows.sortedByDescending(RecentOpenEntity::openedAt)

        override suspend fun delete(path: String) {
            rows.removeAll { it.path == path }
            state.value = rows.toList()
        }

        override suspend fun rename(oldPath: String, newPath: String) {
            val existing = rows.firstOrNull { it.path == oldPath } ?: return
            rows.removeAll { it.path == oldPath || it.path == newPath }
            rows += existing.copy(path = newPath)
            state.value = rows.toList()
        }

        override suspend fun moveUnder(oldPrefix: String, newPrefix: String) {
            val moved = rows.filter { it.path == oldPrefix || it.path.startsWith("$oldPrefix/") }
                .map { it.copy(path = newPrefix + it.path.removePrefix(oldPrefix)) }
            rows.removeAll { row -> row.path == oldPrefix || row.path.startsWith("$oldPrefix/") }
            rows += moved
            state.value = rows.toList()
        }

        override suspend fun deleteUnder(prefix: String) {
            rows.removeAll { it.path == prefix || it.path.startsWith("$prefix/") }
            state.value = rows.toList()
        }

        override suspend fun clear() {
            rows.clear()
            state.value = emptyList()
        }
    }
}
