package com.crowleysimon.files.testing

import com.crowleysimon.files.domain.PickerRequest
import com.crowleysimon.files.ui.screens.home.HomeEvent
import com.crowleysimon.files.ui.screens.home.HomeTab
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PickerFlowTest : FlowTestBase() {
    @Test
    fun multiSelectCollectsTogglesAndDeliversOneClipDataSet() = runTest {
        val folder = seedFolder("Documents")
        val first = seedFile("Documents/one.txt", "one")
        val second = seedFile("Documents/two.txt", "two")
        val viewModel = home()
        val events = mutableListOf<HomeEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.toList(events)
        }
        viewModel.configure(PickerRequest(isPicker = true, mimeTypes = listOf("text/*"), allowMultiple = true))
        viewModel.selectTab(HomeTab.FILES)
        viewModel.openFolder(folder.path)
        advanceUntilIdle()

        viewModel.open(viewModel.folder.value.first { it.path == first.path })
        viewModel.open(viewModel.folder.value.first { it.path == second.path })
        assertEquals(setOf(first.path, second.path), viewModel.selection.value)
        assertTrue(viewModel.selectionMode.value)

        viewModel.deliverSelection()
        advanceUntilIdle()
        assertEquals(
            listOf<HomeEvent>(HomeEvent.Deliver(listOf(first.path, second.path))),
            events,
        )
    }

    @Test
    fun singleSelectDeliversImmediatelyWithoutEnteringSelection() = runTest {
        val file = seedFile("note.txt")
        val viewModel = home()
        val events = mutableListOf<HomeEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.toList(events)
        }
        viewModel.configure(PickerRequest(isPicker = true, mimeTypes = listOf("text/*")))
        viewModel.selectTab(HomeTab.FILES)
        viewModel.openFolder(root.path)
        advanceUntilIdle()

        viewModel.open(viewModel.folder.value.first { it.path == file.path })
        advanceUntilIdle()

        assertTrue(viewModel.selection.value.isEmpty())
        assertEquals(listOf<HomeEvent>(HomeEvent.Deliver(listOf(file.path))), events)
    }
}
