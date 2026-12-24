package com.crowleysimon.files.ui.screens.destination

import com.crowleysimon.files.data.FileRepository
import com.crowleysimon.files.data.FileOpError
import com.crowleysimon.files.data.StorageRootPolicy
import com.crowleysimon.files.domain.DestinationRules
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.testing.FakeMediaStoreRecentSource
import com.crowleysimon.files.testing.FakeRecentOpenDao
import com.crowleysimon.files.testing.FakeStorageLocations
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DestinationTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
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
    fun cancelledOlderDirectoryCannotReplaceTheLatestRequest() = runTest {
        val root = temp.newFolder("latest-directory")
        val source = File(root, "source").apply { mkdir() }
        val older = File(root, "older").apply { mkdir() }
        val latest = File(root, "latest").apply { mkdir() }
        val visible = File(latest, "visible").apply { mkdir() }
        val started = CompletableDeferred<Unit>()
        val locations = FakeStorageLocations(listOf(StorageRoot("primary", "Internal", root.path, false)))
        val viewModel = DestinationViewModel(repository(locations), StorageRootPolicy(locations),
            loadDirectory = { path ->
                if (path == older.canonicalPath) {
                    started.complete(Unit)
                    awaitCancellation()
                } else kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    repository(locations).list(path, com.crowleysimon.files.domain.SortMode.NAME, true, false)
                }
            },
        )
        viewModel.initialize(listOf(source.path), older.path)
        started.await()
        assertFalse("An empty last-loaded path cannot be chosen", viewModel.chooseHere())

        viewModel.open(latest.path)
        advanceUntilIdle()

        assertEquals(latest.canonicalPath, viewModel.currentPath.value)
        assertEquals(listOf(visible.path), viewModel.folders.value.map { it.path })
    }

    @Test
    fun emptyRestoredRootsFailClosedThenALateRootUsesTheCurrentPolicy() = runTest(dispatcher) {
        val root = temp.newFolder("late-root")
        File(root, "allowed").mkdir()
        val locations = FakeStorageLocations(emptyList())
        val viewModel = DestinationViewModel(repository(locations), StorageRootPolicy(locations))

        viewModel.initialize(emptyList(), root.path)
        assertEquals(FileOpError.ROOT_UNAVAILABLE, viewModel.error.value)
        assertFalse(viewModel.chooseHere())

        locations.roots = listOf(StorageRoot("primary", "Internal", root.path, false))
        viewModel.initialize(emptyList(), root.path)
        assertEquals(listOf("allowed"), viewModel.folders.value.map { it.name })
        assertTrue(viewModel.chooseHere())
    }

    @Test
    fun folderBrowserUpdatesRefusalWhenLeavingTheSource() = runTest(dispatcher) {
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
        val viewModel = DestinationViewModel(repository, StorageRootPolicy(FakeStorageLocations(
            listOf(StorageRoot("primary", "Internal", root.path, false)),
        )))

        viewModel.initialize(listOf(source.path), source.path)
        assertTrue(viewModel.refused.value)

        viewModel.open(destination.path)
        assertFalse(viewModel.refused.value)
    }

    @Test
    fun refreshRereadsTheCurrentDirectoryAfterFolderCreation() = runTest(dispatcher) {
        val root = temp.newFolder("created-folder")
        val locations = FakeStorageLocations(listOf(StorageRoot("primary", "Internal", root.path, false)))
        val viewModel = DestinationViewModel(repository(locations), StorageRootPolicy(locations))
        viewModel.initialize(emptyList(), root.path)
        assertTrue(viewModel.folders.value.isEmpty())

        File(root, "Created").mkdir()
        viewModel.refresh()

        assertEquals(listOf("Created"), viewModel.folders.value.map { it.name })
    }

    @Test
    fun multiItemBatchCanConfirmItsUnrelatedDestination() = runTest(dispatcher) {
        val root = temp.newFolder("batch-destination")
        val documents = File(root, "Documents").apply { mkdir() }
        val sources = listOf(
            File(documents, "note.md").apply { writeText("Note") },
            File(documents, "report.txt").apply { writeText("Report") },
            File(documents, "sub").apply { mkdir() },
        )
        val download = File(root, "Download").apply { mkdir() }
        val locations = FakeStorageLocations(listOf(StorageRoot("primary", "Internal", root.path, false)))
        val viewModel = DestinationViewModel(repository(locations), StorageRootPolicy(locations))
        viewModel.initialize(sources.map(File::getPath), documents.path)
        viewModel.open(download.path)

        assertEquals(download.canonicalPath, viewModel.currentPath.value)
        assertFalse(viewModel.refused.value)
        assertTrue("All unrelated source types must permit the unrelated destination", viewModel.chooseHere())
    }

    private fun repository(locations: FakeStorageLocations) = FileRepository(
        locations = locations,
        recentMedia = FakeMediaStoreRecentSource(),
        recentOpens = FakeRecentOpenDao(),
        clock = Clock.systemUTC(),
        io = Dispatchers.Unconfined,
    )
}
