package com.crowleysimon.files.ui.screens.search

import androidx.lifecycle.SavedStateHandle
import com.crowleysimon.files.data.FileRepository
import com.crowleysimon.files.data.RecentMediaFile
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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun scopedSearchCombinesLocalAndMediaResultsAndDeduplicates() = runTest {
        val root = temp.newFolder("storage")
        val documents = File(root, "Documents").apply { mkdir() }
        val note = File(documents, "note.txt").apply { writeText("n") }
        val photo = File(root, "photo.jpg").apply { writeText("p") }
        val media = FakeMediaStoreRecentSource(
            searchFiles = listOf(
                RecentMediaFile(note.path, note.name, 1, 1, 1, "text/plain"),
                RecentMediaFile(photo.path, photo.name, 1, 1, 1, "image/jpeg"),
            ),
        )
        val viewModel = SearchViewModel(repository(root, media), FakeSettingsStore(), SavedStateHandle())
        viewModel.configure(root.path, listOf("text/*"))
        viewModel.setQuery("note")
        viewModel.runSearch()
        advanceUntilIdle()

        assertEquals(listOf(note.path), viewModel.results.value.map { it.path })
    }

    @Test
    fun nullScopeSearchesMediaOnly() = runTest {
        val root = temp.newFolder("storage")
        val photo = File(root, "photo.jpg").apply { writeText("p") }
        val media = FakeMediaStoreRecentSource(
            searchFiles = listOf(RecentMediaFile(photo.path, photo.name, 1, 1, 1, "image/jpeg")),
        )
        val viewModel = SearchViewModel(repository(root, media), FakeSettingsStore(), SavedStateHandle())
        viewModel.configure(null, listOf("*/*"))
        viewModel.setQuery("photo")
        viewModel.runSearch()
        advanceUntilIdle()

        assertEquals(listOf(photo.path), viewModel.results.value.map { it.path })
    }

    @Test
    fun queryAndScopeAreRestoredAfterProcessDeath() = runTest {
        val root = temp.newFolder("storage")
        val handle = SavedStateHandle()
        val first = SearchViewModel(repository(root, FakeMediaStoreRecentSource()), FakeSettingsStore(), handle)
        first.configure(root.path, listOf("*/*"))
        first.setQuery("note")

        val restored = SearchViewModel(repository(root, FakeMediaStoreRecentSource()), FakeSettingsStore(), handle)

        assertEquals("note", restored.query.value)
        assertEquals(root.path, restored.scopePath.value)
    }

    @Test
    fun resetClearsTheQueryScopeAndSavedState() = runTest {
        val root = temp.newFolder("storage")
        val handle = SavedStateHandle()
        val viewModel = SearchViewModel(
            repository(root, FakeMediaStoreRecentSource()),
            FakeSettingsStore(),
            handle,
        )
        viewModel.configure(root.path, listOf("*/*"))
        viewModel.setQuery("note")

        viewModel.reset()

        assertEquals("", viewModel.query.value)
        assertNull(viewModel.scopePath.value)
        assertTrue(viewModel.results.value.isEmpty())
        val reopened = SearchViewModel(
            repository(root, FakeMediaStoreRecentSource()),
            FakeSettingsStore(),
            handle,
        )
        assertEquals("", reopened.query.value)
        assertNull(reopened.scopePath.value)
    }

    @Test
    fun blankAndUnmatchedQueriesProduceNoResults() = runTest {
        val root = temp.newFolder("storage")
        val viewModel = SearchViewModel(repository(root, FakeMediaStoreRecentSource()), FakeSettingsStore(), SavedStateHandle())
        viewModel.configure(root.path, listOf("*/*"))
        viewModel.setQuery("missing")
        viewModel.runSearch()
        advanceUntilIdle()
        assertTrue(viewModel.results.value.isEmpty())

        viewModel.setQuery("   ")
        viewModel.runSearch()
        advanceUntilIdle()
        assertTrue(viewModel.results.value.isEmpty())
    }

    private fun repository(root: File, media: FakeMediaStoreRecentSource): FileRepository =
        FileRepository(
            locations = FakeStorageLocations(listOf(StorageRoot("primary", "Internal", root.path, false))),
            recentMedia = media,
            recentOpens = FakeRecentOpenDao(),
            clock = clock,
            io = Dispatchers.Unconfined,
        )
}
