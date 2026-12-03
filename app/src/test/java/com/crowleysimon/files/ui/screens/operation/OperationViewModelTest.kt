package com.crowleysimon.files.ui.screens.operation

import com.crowleysimon.files.data.FileOperations
import com.crowleysimon.files.data.RecentOpenEntity
import com.crowleysimon.files.data.RecentOpensRepository
import com.crowleysimon.files.testing.FakeRecentOpenDao
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class OperationViewModelTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)
    private lateinit var dao: FakeRecentOpenDao

    @Before
    fun setUp() {
        dao = FakeRecentOpenDao()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun copyReportsProgressAndFinishesWithBothFiles() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val root = temp.newFolder("copy")
        val source = File(root, "source").apply { mkdir() }
        val destination = File(root, "target").apply { mkdir() }
        File(source, "a.txt").writeText("a")
        File(source, "b.txt").writeText("b")
        val viewModel = viewModel()

        viewModel.start(listOf(File(source, "a.txt").path, File(source, "b.txt").path), destination.path, move = false)
        advanceUntilIdle()

        val state = viewModel.state.value as OperationState.Done
        assertEquals(2, state.report.succeeded.size)
        assertTrue(File(destination, "a.txt").isFile)
        assertTrue(File(destination, "b.txt").isFile)
    }

    @Test
    fun startIsIdempotent() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val root = temp.newFolder("idempotent")
        val source = File(root, "a.txt").apply { writeText("a") }
        val destination = File(root, "target").apply { mkdir() }
        val viewModel = viewModel()

        viewModel.start(listOf(source.path), destination.path, move = false)
        viewModel.start(listOf(source.path), destination.path, move = false)
        advanceUntilIdle()

        val state = viewModel.state.value as OperationState.Done
        assertEquals(1, state.report.succeeded.size)
    }

    @Test
    fun moveRewritesRecentHistory() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val root = temp.newFolder("move")
        val source = File(root, "move.txt").apply { writeText("m") }
        val destination = File(root, "target").apply { mkdir() }
        dao.upsert(RecentOpenEntity(source.path, 100))
        val viewModel = viewModel()

        viewModel.start(listOf(source.path), destination.path, move = true)
        advanceUntilIdle()

        assertTrue(File(destination, "move.txt").isFile)
        assertEquals(listOf(File(destination, "move.txt").path), dao.rows.map { it.path })
    }

    @Test
    fun deleteForgetsRecentFilesAndFolders() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val root = temp.newFolder("delete")
        val folder = File(root, "folder").apply { mkdir() }
        val file = File(folder, "inside.txt").apply { writeText("x") }
        dao.upsert(RecentOpenEntity(file.path, 100))
        val viewModel = viewModel()

        viewModel.start(listOf(folder.path), destination = "", move = false)
        advanceUntilIdle()

        assertTrue(!folder.exists())
        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun cancelSetsCancelledWithoutRunningTheJob() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val root = temp.newFolder("cancel")
        val source = File(root, "a.txt").apply { writeText("a") }
        val destination = File(root, "target").apply { mkdir() }
        val viewModel = viewModel()

        viewModel.start(listOf(source.path), destination.path, move = false)
        viewModel.cancel()
        advanceUntilIdle()

        val state = viewModel.state.value as OperationState.Done
        assertTrue(state.report.cancelled)
    }

    private fun viewModel(): OperationViewModel {
        val recent = RecentOpensRepository(
            dao = dao,
            clock = clock,
            appScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
        return OperationViewModel(FileOperations(Dispatchers.Unconfined), recent)
    }
}
