package com.crowleysimon.files.testing

import com.crowleysimon.files.ui.screens.home.HomeEvent
import com.crowleysimon.files.ui.screens.home.HomeTab
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseFlowTest : FlowTestBase() {
    @Test
    fun browseIntoAFolderOpenAFileAndWalkBackOut() = runTest {
        val folder = seedFolder("Documents")
        val file = seedFile("Documents/note.txt")
        val viewModel = home()
        val events = mutableListOf<HomeEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.toList(events)
        }
        advanceUntilIdle()

        viewModel.selectTab(HomeTab.FILES)
        viewModel.openFolder(folder.path)
        advanceUntilIdle()
        assertEquals(folder.path, viewModel.folderPath.value)
        assertEquals(listOf(file.name), viewModel.folder.value.map { it.name })

        viewModel.open(viewModel.folder.value.single())
        advanceUntilIdle()
        assertEquals(listOf<HomeEvent>(HomeEvent.OpenFile(file.path)), events)

        assertTrue(viewModel.back())
        assertEquals(root.path, viewModel.folderPath.value)
        assertTrue(viewModel.back())
        assertNull(viewModel.folderPath.value)
        assertEquals(HomeTab.FILES, viewModel.tab.value)
        assertTrue(viewModel.back())
        assertEquals(HomeTab.RECENT, viewModel.tab.value)
    }
}
