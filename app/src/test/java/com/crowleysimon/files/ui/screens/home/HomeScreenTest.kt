package com.crowleysimon.files.ui.screens.home

import com.crowleysimon.files.domain.PickerRequest
import com.crowleysimon.files.testing.robots.home.HomeScreenRobot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeScreenTest {
    @get:Rule
    val home = HomeScreenRobot()

    @Test
    fun downMovesThroughRecentRowsAndCallOpensTheFocusedOne() {
        home.render(home.recentState())

        home.assertRowDisplayed("one.txt")
        home.focusList()
        home.moveDown()
        home.openFocusedRow()

        home.assertOpenedRecent(home.second)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h480dp")
    fun dateGroupHeaderStaysVisibleWhenMovingFocusInsideTheViewport() {
        home.render(home.yesterdayState())

        home.assertTextDisplayed("YESTERDAY")
        val headerTopAtLaunch = home.headerTop("YESTERDAY")

        home.focusList()
        home.moveDown()

        home.assertRowSelected("y1.txt")
        home.assertTextDisplayed("YESTERDAY")
        val headerTopAfterDown = home.headerTop("YESTERDAY")
        assertEquals(headerTopAtLaunch, headerTopAfterDown, 0.5f)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h480dp")
    fun movingDownOntoAPartlyVisibleRowKeepsTheViewportPinned() {
        home.render(home.yesterdayState())

        home.assertTextDisplayed("YESTERDAY")
        val headerTopAtLaunch = home.headerTop("YESTERDAY")
        val listBottom = home.listBottom()

        home.focusList()
        home.moveDown(times = 2)
        home.assertRowSelected("y2.txt")
        home.assertRowOnlyPartlyVisible("y3.txt", listBottom)

        home.moveDown()

        home.assertRowSelected("y3.txt")
        home.assertTextDisplayed("YESTERDAY")
        val headerTopAfterDown = home.headerTop("YESTERDAY")
        assertEquals(headerTopAtLaunch, headerTopAfterDown, 0.5f)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h480dp")
    fun wrappingUpToTheLastRecentRowScrollsItClearOfTheHintBar() {
        val files = home.recentFiles("r")
        home.render(home.recentState(files))

        home.assertRowSelected(files.first().name)
        home.focusList()
        home.moveUp()

        home.assertRowSelected(files.last().name)
        home.assertFocusedRowFitsInsideTheList(files.last().name)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h480dp")
    fun jumpingToTheLastRecentRowScrollsItClearOfTheHintBar() {
        val files = home.recentFiles("r")
        home.render(home.recentState(files))

        home.focusList()
        home.jumpToSeventhRow()

        home.assertRowSelected(files.last().name)
        home.assertFocusedRowFitsInsideTheList(files.last().name)
    }

    @Test
    fun rightSwitchesTabsAndStarOpensActionsForTheFocusedRow() {
        home.render(home.recentState())

        home.focusList()
        home.moveRight()
        home.assertChangedTab(HomeTab.FILES)

        home.openFocusedRowActions()
        home.assertActionPath(home.first.path)
    }

    @Test
    fun numberKeysJumpPastSectionHeaders() {
        home.render(home.recentState())

        home.focusList()
        home.jumpToSecondRow()
        home.openFocusedRow()

        home.assertOpenedRecent(home.second)
    }

    @Test
    fun everyHintTapsTheSameActionAsItsHardwareShortcut() {
        home.render(home.recentState(), withBackHandler = true)

        home.clickSearchHint()
        home.assertSearchScope(null)
        home.clickActionsHint()
        home.assertActionPath(home.first.path)
        home.assertTagAbsent("hint-◀▶")
        home.assertTagAbsent("hint-1-9")
        home.assertTagAbsent("hint-Back")

        home.clickCallHint()
        home.assertOpenedRecent(home.first)
        home.assertRowSelected("one.txt")
    }

    @Test
    fun selectionModeShowsBackClearHint() {
        home.render(
            home.recentState().copy(
                selectionMode = true,
                selection = setOf(home.first.path),
            ),
            withBackHandler = true,
        )

        home.assertTextDisplayed("Clear")
        home.clickBackHint()
        home.assertBackCount(1)
    }

    @Test
    fun recentTabDoesNotShowAStaleFilesFolderPath() {
        home.render(
            home.recentState().copy(
                tab = HomeTab.RECENT,
                folderPath = "/storage/emulated/0/Download",
            ),
        )

        home.assertTextAbsent("/storage/emulated/0/Download")
    }

    @Test
    fun pickerSingleStarHintNamesTheFocusedFile() {
        home.render(
            home.recentState().copy(
                picker = PickerRequest(isPicker = true, mimeTypes = listOf("text/plain")),
            ),
        )

        home.assertRowSelected("one.txt")
        home.clickActionsHint()
        home.assertActionPath(home.first.path)
    }

    @Test
    fun pickerMultiSelectNavigatesIntoFoldersInsteadOfSelectingThem() {
        val folder = home.fileEntry("Child", isDirectory = true)
        home.render(
            HomeUiState(
                tab = HomeTab.FILES,
                folderPath = "/storage",
                folder = listOf(folder),
                selectionMode = true,
                picker = PickerRequest(isPicker = true, allowMultiple = true),
            ),
        )

        home.focusList()
        home.openFocusedRow()

        home.assertOpenedEntry(folder)
        home.assertToggledPath(null)
    }

    @Test
    fun callHintSaysOpenWhenCallOpensTheFocusedFile() {
        home.render(home.recentState())

        home.assertCallHint("Open")
        home.clickCallHint()
        home.assertOpenedRecent(home.first)
    }

    @Test
    fun callHintSaysSelectWhenCallSelectsTheFocusedFileInAPicker() {
        val file = home.fileEntry("note.txt", isDirectory = false)
        home.render(
            HomeUiState(
                tab = HomeTab.FILES,
                folderPath = "/storage",
                folder = listOf(file),
                picker = PickerRequest(isPicker = true),
            ),
        )

        home.assertCallHint("Select")
        home.clickCallHint()
        home.assertOpenedEntry(file)
    }

    @Test
    fun callHintSaysOpenFolderWhenCallOpensTheFocusedPickerFolder() {
        val folder = home.fileEntry("Child", isDirectory = true)
        home.render(
            HomeUiState(
                tab = HomeTab.FILES,
                folderPath = "/storage",
                folder = listOf(folder),
                picker = PickerRequest(isPicker = true),
            ),
        )

        home.assertCallHint("Open folder")
        home.clickCallHint()
        home.assertOpenedEntry(folder)
    }

    @Test
    fun callHintSaysActionsWhenCallRunsSelectionActions() {
        home.render(
            home.recentState().copy(
                selectionMode = true,
                selection = setOf(home.first.path),
            ),
        )

        home.assertCallHint("Actions")
        home.clickCallHint()
        home.assertSelectionActionsCount(1)
    }

    @Test
    fun callHintSaysReturnWhenCallDeliversAMultiPickerSelection() {
        home.render(
            home.recentState().copy(
                selectionMode = true,
                selection = setOf(home.first.path),
                picker = PickerRequest(isPicker = true, allowMultiple = true),
            ),
        )

        home.assertCallHint("Return")
        home.clickCallHint()
        home.assertDeliverSelectionCount(1)
    }

    @Test
    fun errorsArePersistentContentNotAnEmptyFolder() {
        home.render(HomeUiState(tab = HomeTab.FILES, errorText = "This folder cannot be read"))

        home.assertTextDisplayed("This folder cannot be read")
        home.assertTextAbsent("This folder is empty")
    }
}
