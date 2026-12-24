package com.crowleysimon.files.data

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecentOpensRepositoryTest {
    private val dao = com.crowleysimon.files.testing.InMemoryRecentDao()
    private val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun backgroundRecordUsesTheClockAndDeduplicates() = runTest {
        val repository = RecentOpensRepository(dao, clock, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        repository.recordInBackground(listOf("/a", "/b", "/a"))
        assertEquals(listOf("/a", "/b"), dao.rows.map { it.path }.sorted())
        assertEquals(clock.millis(), dao.rows.first { it.path == "/a" }.openedAt)
        assertEquals(clock.millis() + 1, dao.rows.first { it.path == "/b" }.openedAt)
    }

    @Test
    fun renameMoveAndForgetKeepHistoryConsistent() = runTest {
        val repository = RecentOpensRepository(dao, clock, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        repository.recordNow(listOf("/root/file.txt", "/root/folder/a.txt"), clock.millis())
        repository.rename("/root/file.txt", "/root/new.txt")
        repository.move("/root/folder", "/root/moved")
        repository.forget(listOf("/root/moved/a.txt"))
        assertEquals(listOf("/root/new.txt"), dao.rows.map { it.path })
    }

    @Test
    fun batchedRecordsAreRetainedNewestFirst() = runTest {
        val repository = RecentOpensRepository(dao, clock, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        repository.recordNow(List(2_100) { "/$it/file" }, clock.millis())
        assertEquals(2_000, dao.rows.size)
        assertEquals("/2099/file", dao.top(1).single().path)
    }
}
