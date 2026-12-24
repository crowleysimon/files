package com.crowleysimon.files.ui.screens.operation

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.crowleysimon.files.data.FileOperations
import com.crowleysimon.files.data.FileOpError
import com.crowleysimon.files.data.EntryStatus
import com.crowleysimon.files.data.FilesDatabase
import com.crowleysimon.files.data.OperationCoordinator
import com.crowleysimon.files.data.OperationStatus
import com.crowleysimon.files.data.RecentOpenEntity
import com.crowleysimon.files.data.RecentOpensRepository
import com.crowleysimon.files.data.StorageRootPolicy
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.testing.FakeRecentOpenDao
import com.crowleysimon.files.testing.FakeStorageLocations
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OperationViewModelTest {
    @get:Rule val temp = TemporaryFolder()
    private val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun journalCompletionFeedsTheViewModelAndRecents() = runTest {
        val root = temp.newFolder("storage")
        val source = File(root, "move.txt").apply { writeText("m") }
        val target = File(root, "target").apply { mkdir() }
        val database = database()
        val recentDao = FakeRecentOpenDao().apply { upsert(RecentOpenEntity(source.path, 100)) }
        val coordinator = coordinator(database, recentDao, root)
        val id = coordinator.create("MOVE", listOf(source.path), target.path)
        advanceUntilIdle()
        assertTrue(File(target, source.name).isFile)
        assertEquals(listOf(File(target, source.name).path), recentDao.rows.map { it.path })
        assertEquals(OperationStatus.DONE, database.operationDao().operation(id)?.state)
        assertEquals(EntryStatus.SUCCEEDED, database.operationDao().entries(id).single().state)
        val vm = OperationViewModel(coordinator)
        vm.start(id)
        advanceUntilIdle()
        assertEquals(listOf(source.path), (vm.state.value as OperationState.Done).report.succeeded)
        database.close()
    }

    @Test
    fun failuresAndCancellationRemainInSettledReport() = runTest {
        val root = temp.newFolder("cancel-storage")
        val source = File(root, "a.txt").apply { writeText("a") }
        val destination = File(root, "target").apply { mkdir() }
        val database = database()
        val coordinator = coordinator(database, FakeRecentOpenDao(), root, CoroutineScope(kotlinx.coroutines.test.StandardTestDispatcher(testScheduler)))
        val id = coordinator.create("COPY", listOf(source.path), destination.path)
        coordinator.cancel(id)
        advanceUntilIdle()
        val vm = OperationViewModel(coordinator)
        vm.start(id)
        advanceUntilIdle()
        val state = vm.state.value as OperationState.Done
        assertTrue(state.report.cancelled)
        assertEquals(1, state.report.succeeded.size + state.report.failed.size + state.report.partial.size)
        assertEquals(OperationStatus.CANCELLED, database.operationDao().operation(id)?.state)
        database.close()
    }

    private fun database() = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(), FilesDatabase::class.java,
    ).allowMainThreadQueries().setQueryExecutor(Runnable::run).setTransactionExecutor(Runnable::run).build()

    private fun coordinator(database: FilesDatabase, recent: FakeRecentOpenDao, root: File, scope: CoroutineScope = CoroutineScope(Dispatchers.Unconfined)): OperationCoordinator {
        val policy = StorageRootPolicy(FakeStorageLocations(listOf(StorageRoot("root", "Root", root.path, false))))
        val recents = RecentOpensRepository(recent, clock, CoroutineScope(Dispatchers.Unconfined))
        return OperationCoordinator(database.operationDao(), FileOperations(Dispatchers.Unconfined, policy), policy,
            recents, scope)
    }
}
