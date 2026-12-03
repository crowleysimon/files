package com.crowleysimon.files.ui.screens.destination

import com.crowleysimon.files.data.FileOperations
import com.crowleysimon.files.data.FileRepository
import com.crowleysimon.files.domain.DestinationRules
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.testing.FakeMediaStoreRecentSource
import com.crowleysimon.files.testing.FakeRecentOpenDao
import com.crowleysimon.files.testing.FakeStorageLocations
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DestinationTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun refusesAStateInsideItsOwnSource() {
        assertTrue(DestinationRules.refuses(listOf("/storage/A"), "/storage/A"))
        assertTrue(DestinationRules.refuses(listOf("/storage/A"), "/storage/A/B"))
        assertFalse(DestinationRules.refuses(listOf("/storage/A"), "/storage/B"))
        assertFalse(DestinationRules.refuses(listOf("/storage/A"), "/storage/AB"))
    }

    @Test
    fun folderBrowserUpdatesRefusalWhenLeavingTheSource() {
        val root = temp.newFolder("storage")
        val source = File(root, "Source").apply { mkdir() }
        val destination = File(root, "Target").apply { mkdir() }
        val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)
        val repository = FileRepository(
            locations = FakeStorageLocations(listOf(StorageRoot("primary", "Internal", root.path, false))),
            recentMedia = FakeMediaStoreRecentSource(),
            recentOpens = FakeRecentOpenDao(),
            clock = clock,
            io = Dispatchers.Unconfined,
        )
        val viewModel = DestinationViewModel(repository, FileOperations(Dispatchers.Unconfined))

        viewModel.initialize(source.path, listOf(source.path))
        assertTrue(viewModel.refused.value)

        viewModel.open(destination.path)
        assertFalse(viewModel.refused.value)
    }
}
