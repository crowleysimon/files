package com.crowleysimon.files.testing

import com.crowleysimon.files.data.FileRepository
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.ui.screens.home.HomeViewModel
import androidx.lifecycle.SavedStateHandle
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
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** Real repository + real ViewModel flows over a temporary storage root. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class FlowTestBase {
    @get:Rule
    val temp = TemporaryFolder()

    protected val clock: Clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)
    protected lateinit var root: File
    protected lateinit var repository: FileRepository
    protected lateinit var opens: FakeRecentOpenDao
    protected lateinit var settings: FakeSettingsStore

    @Before
    fun flowSetUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        root = temp.newFolder("storage")
        opens = FakeRecentOpenDao()
        settings = FakeSettingsStore()
        repository = FileRepository(
            locations = FakeStorageLocations(listOf(StorageRoot("primary", "Internal", root.path, false))),
            recentMedia = FakeMediaStoreRecentSource(),
            recentOpens = opens,
            clock = clock,
            io = Dispatchers.Unconfined,
        )
    }

    @After
    fun flowTearDown() {
        Dispatchers.resetMain()
    }

    protected fun seedFile(relativePath: String, contents: String = "contents"): File {
        val file = File(root, relativePath)
        file.parentFile?.mkdirs()
        file.writeText(contents)
        return file
    }

    protected fun seedFolder(relativePath: String): File =
        File(root, relativePath).apply { mkdirs() }

    protected fun home(): HomeViewModel = HomeViewModel(repository, settings, clock, SavedStateHandle(),
        com.crowleysimon.files.data.SelectionStore(FakeSelectionDao(), Dispatchers.Unconfined))
}
