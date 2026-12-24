package com.crowleysimon.files.ui.screens.home

import androidx.lifecycle.SavedStateHandle
import com.crowleysimon.files.data.FileRepository
import com.crowleysimon.files.domain.PickerRequest
import com.crowleysimon.files.data.RecentMediaFile
import com.crowleysimon.files.data.RecentOpenEntity
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.RecentPeriod
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.testing.FakeMediaStoreRecentSource
import com.crowleysimon.files.testing.FakeRecentOpenDao
import com.crowleysimon.files.testing.FakeSettingsStore
import com.crowleysimon.files.testing.FakeStorageLocations
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var root: File
    private lateinit var documents: File
    private lateinit var media: FakeMediaStoreRecentSource
    private lateinit var opens: FakeRecentOpenDao
    private lateinit var settings: FakeSettingsStore
    private lateinit var selections: com.crowleysimon.files.data.SelectionStore
    private lateinit var viewModel: HomeViewModel

    private val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        root = temp.newFolder("storage")
        File(root, "Download").mkdir()
        documents = File(root, "Documents").apply { mkdir() }
        File(documents, "b.txt").writeText("b")
        File(documents, "a.txt").writeText("a")
        File(documents, ".hidden").writeText("h")
        File(root, "root.txt").writeText("r")
        media = FakeMediaStoreRecentSource()
        opens = FakeRecentOpenDao()
        settings = FakeSettingsStore()
        selections = com.crowleysimon.files.data.SelectionStore(com.crowleysimon.files.testing.FakeSelectionDao(), Dispatchers.Unconfined)
        viewModel = newViewModel()
    }

    private fun newViewModel(handle: SavedStateHandle = SavedStateHandle()): HomeViewModel =
        HomeViewModel(
            repository = FileRepository(
                locations = FakeStorageLocations(listOf(StorageRoot("primary", "Internal", root.path, false))),
                recentMedia = media,
                recentOpens = opens,
                clock = clock,
                io = Dispatchers.Unconfined,
            ),
            settingsStore = settings,
            clock = clock,
            savedStateHandle = handle,
            selections = selections,
        )

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun recentTabLoadsAndGroupsFiles() = runTest {
        val today = File(root, "today.txt").apply { writeText("t"); setLastModified(clock.millis() - 1000) }
        val yesterday = File(root, "yesterday.txt").apply { writeText("y"); setLastModified(clock.millis() - 24 * 60 * 60 * 1000) }
        media.recentFiles = listOf(
            RecentMediaFile(today.path, today.name, 1, today.lastModified(), today.lastModified(), "text/plain"),
            RecentMediaFile(yesterday.path, yesterday.name, 1, yesterday.lastModified(), yesterday.lastModified(), "text/plain"),
        )

        viewModel.refresh()

        assertEquals(HomeTab.RECENT, viewModel.tab.value)
        assertEquals(listOf(RecentPeriod.TODAY, RecentPeriod.YESTERDAY), viewModel.recent.value.map { it.period })
        assertEquals(listOf("today.txt"), viewModel.recent.value[0].files.map { it.name })
    }

    @Test
    fun switchingTabsKeepsTheFilesFolderAndItsContents() = runTest {
        viewModel.openFolder(documents.path)
        assertEquals(HomeTab.FILES, viewModel.tab.value)
        assertEquals(documents.path, viewModel.folderPath.value)
        assertTrue(viewModel.folder.value.any { it.name == "a.txt" })

        viewModel.selectTab(HomeTab.RECENT)
        assertEquals(documents.path, viewModel.folderPath.value)
        viewModel.selectTab(HomeTab.FILES)

        assertEquals(documents.path, viewModel.folderPath.value)
        assertEquals(listOf("a.txt", "b.txt"), viewModel.folder.value.map { it.name })
    }

    @Test
    fun folderListingUsesSortAndHiddenSettings() = runTest {
        settings.set(com.crowleysimon.files.data.FilesSettings(showHidden = true))
        viewModel.openFolder(documents.path)

        assertEquals(listOf(".hidden", "a.txt", "b.txt"), viewModel.folder.value.map { it.name })
        settings.set(com.crowleysimon.files.data.FilesSettings(showHidden = false, sortAscending = false))
        viewModel.refresh()

        assertEquals(listOf("b.txt", "a.txt"), viewModel.folder.value.map { it.name })
    }

    @Test
    fun selectionTogglesSelectAllAndClear() = runTest {
        viewModel.openFolder(documents.path)
        val entries = viewModel.folder.value
        viewModel.enterSelection(entries[0].path)
        viewModel.toggleSelection(entries[1].path)

        assertEquals(setOf(entries[0].path, entries[1].path), viewModel.selection.value)
        assertTrue(viewModel.selectionMode.value)

        viewModel.selectAll(entries)
        assertEquals(entries.map { it.path }.toSet(), viewModel.selection.value)

        viewModel.clearSelection()
        assertEquals(emptySet<String>(), viewModel.selection.value)
        assertFalse(viewModel.selectionMode.value)
    }

    @Test
    fun backLeavesSelectionThenWalksUpAndFinallySwitchesToRecent() = runTest {
        assertFalse(viewModel.back())

        viewModel.selectTab(HomeTab.FILES)
        assertTrue(viewModel.back())
        assertEquals(HomeTab.RECENT, viewModel.tab.value)

        viewModel.selectTab(HomeTab.FILES)
        viewModel.openFolder(documents.path)
        viewModel.enterSelection(viewModel.folder.value.first().path)
        assertTrue(viewModel.back())
        assertEquals(emptySet<String>(), viewModel.selection.value)
        assertEquals(documents.path, viewModel.folderPath.value)

        assertTrue(viewModel.back())
        assertEquals(root.path, viewModel.folderPath.value)
        assertTrue(viewModel.back())
        assertNull(viewModel.folderPath.value)
        assertTrue(viewModel.back())
        assertEquals(HomeTab.RECENT, viewModel.tab.value)
        assertFalse(viewModel.back())
    }

    @Test
    fun tabFolderAndSelectionAreRestoredFromSavedStateAfterProcessDeath() = runTest {
        val handle = SavedStateHandle()
        val first = newViewModel(handle)
        first.openFolder(documents.path)
        advanceUntilIdle()
        val selected = first.folder.value.first().path
        first.enterSelection(selected)

        val restored = newViewModel(handle)
        advanceUntilIdle()

        assertEquals(HomeTab.FILES, restored.tab.value)
        assertEquals(documents.path, restored.folderPath.value)
        assertEquals(setOf(selected), restored.selection.value)
        assertTrue(restored.selectionMode.value)
        assertTrue(restored.folder.value.any { it.path == selected })
    }

    @Test
    fun pickerFiltersRecentsByCallerMimeTypes() = runTest {
        val image = File(root, "photo.png").apply { writeText("p") }
        val text = File(root, "note.txt").apply { writeText("n") }
        media.recentFiles = listOf(
            RecentMediaFile(image.path, image.name, 1, 100, 100, "image/png"),
            RecentMediaFile(text.path, text.name, 1, 90, 90, "text/plain"),
        )
        viewModel.configure(PickerRequest(isPicker = true, mimeTypes = listOf("text/*")))

        assertEquals(listOf("note.txt"), viewModel.recent.value.flatMap { group -> group.files.map { it.name } })
    }

    @Test
    fun pickerFiltersTheFilesTabByCallerMimeTypesButKeepsFolders() = runTest {
        val text = File(documents, "keep.txt").apply { writeText("t") }
        val image = File(documents, "skip.png").apply { writeText("i") }
        val child = File(documents, "Child").apply { mkdir() }
        viewModel.configure(PickerRequest(isPicker = true, mimeTypes = listOf("text/*")))
        viewModel.selectTab(HomeTab.FILES)
        viewModel.openFolder(documents.path)
        advanceUntilIdle()

        assertTrue(viewModel.folder.value.any { it.name == text.name })
        assertTrue(viewModel.folder.value.any { it.name == child.name })
        assertFalse(viewModel.folder.value.any { it.name == image.name })
    }

    @Test
    fun storageRootsCannotEnterBatchSelection() = runTest {
        viewModel.selectTab(HomeTab.FILES)
        advanceUntilIdle()

        viewModel.enterSelection(root.path)
        viewModel.toggleSelection(root.path)

        assertTrue(viewModel.selection.value.isEmpty())
        assertFalse(viewModel.selectionMode.value)
    }

    @Test
    fun pickerSelectAllVisibleNeverSelectsAFolder() = runTest {
        val text = File(documents, "keep.txt").apply { writeText("t") }
        val folder = File(documents, "Child").apply { mkdir() }
        viewModel.configure(PickerRequest(isPicker = true, mimeTypes = listOf("text/*"), allowMultiple = true))
        viewModel.selectTab(HomeTab.FILES)
        viewModel.openFolder(documents.path)
        advanceUntilIdle()

        viewModel.selectAllVisible()
        viewModel.toggleSelection(folder.path)

        assertTrue(text.path in viewModel.selection.value)
        assertFalse(folder.path in viewModel.selection.value)
    }

    @Test
    fun pickerSingleDeliversAndRecordsTheSelection() = runTest {
        val file = File(root, "pick.txt").apply { writeText("p") }
        media.recentFiles = listOf(RecentMediaFile(file.path, file.name, 1, 100, 100, "text/plain"))
        viewModel.configure(PickerRequest(isPicker = true, mimeTypes = listOf("text/*")))
        val events = mutableListOf<HomeEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.toList(events)
        }

        viewModel.open(viewModel.recent.value.flatMap { it.files }.single())

        advanceUntilIdle()
        assertEquals(listOf<HomeEvent>(HomeEvent.Deliver(listOf(file.path))), events)
        assertTrue(opens.rows.any { it.path == file.path })
    }

    @Test
    fun pickerMultiTogglesAndDeliversOnCall() = runTest {
        val first = File(root, "one.txt").apply { writeText("1") }
        val second = File(root, "two.txt").apply { writeText("2") }
        media.recentFiles = listOf(
            RecentMediaFile(first.path, first.name, 1, 100, 100, "text/plain"),
            RecentMediaFile(second.path, second.name, 1, 90, 90, "text/plain"),
        )
        viewModel.configure(PickerRequest(isPicker = true, mimeTypes = listOf("text/*"), allowMultiple = true))
        val events = mutableListOf<HomeEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.toList(events)
        }
        val recents = viewModel.recent.value.flatMap { it.files }

        viewModel.open(recents[0])
        viewModel.open(recents[1])
        advanceUntilIdle()
        assertEquals(setOf(first.path, second.path), viewModel.selection.value)
        assertTrue(events.isEmpty())

        viewModel.deliverSelection()
        advanceUntilIdle()
        assertEquals(
            listOf<HomeEvent>(HomeEvent.Deliver(listOf(first.path, second.path))),
            events,
        )
    }

    @Test
    fun openingANormalFileRecordsItAndEmitsOpen() = runTest {
        val file = File(root, "open.txt").apply { writeText("o") }
        val entry = FileEntry(file.path, file.name, false, 1, 100, 100, "text/plain", false)
        val events = mutableListOf<HomeEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.toList(events)
        }

        viewModel.open(entry)

        advanceUntilIdle()
        assertEquals(listOf<HomeEvent>(HomeEvent.OpenFile(file.path)), events)
        assertTrue(opens.rows.any { it.path == file.path })
    }

    @Test
    fun refreshDoesNotLeaveStaleSelectionAfterOperation() = runTest {
        // Set up selection (simulating files selected before a delete/move operation)
        val file = File(root, "sel.txt").apply { writeText("s") }
        viewModel.openFolder(documents.path)
        viewModel.enterSelection(file.path)

        assertTrue(viewModel.selectionMode.value)
        assertTrue(file.path in viewModel.selection.value)

        // Simulate what happens after a delete/move operation completes:
        // OperationDestination.onDone() calls clearSelection() before refresh().
        viewModel.clearSelection()
        viewModel.refresh()
        advanceUntilIdle()

        assertFalse(viewModel.selectionMode.value)
        assertTrue(viewModel.selection.value.isEmpty())
    }
}
