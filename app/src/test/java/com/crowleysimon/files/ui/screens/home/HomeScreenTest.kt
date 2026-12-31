package com.crowleysimon.files.ui.screens.home

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.PickerRequest
import com.crowleysimon.files.domain.RecentFile
import com.crowleysimon.files.domain.RecentGroup
import com.crowleysimon.files.domain.RecentPeriod
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.domain.StorageShortcut
import com.crowleysimon.files.ui.theme.FilesTheme
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)
    private val first = RecentFile("/storage/one.txt", "one.txt", 1, clock.millis(), clock.millis(), 0, "text/plain")
    private val second = RecentFile("/storage/two.txt", "two.txt", 1, clock.millis() - 1, clock.millis() - 1, 0, "text/plain")

    @Test
    fun downMovesThroughRecentRowsAndCallOpensTheFocusedOne() {
        var opened: RecentFile? = null
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = recentState(),
                    onTabChange = {},
                    onOpenRecent = { opened = it },
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithText("one.txt").assertIsDisplayed()
        composeRule.onNodeWithTag("home-list").requestFocus()
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.DirectionCenter) }

        composeRule.runOnIdle { assertEquals(second, opened) }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h480dp")
    fun dateGroupHeaderStaysVisibleWhenMovingFocusInsideTheViewport() {
        val yesterdayFiles = listOf(first) + (1..7).map { n ->
            RecentFile(
                path = "/storage/y$n.txt",
                name = "y$n.txt",
                size = 1,
                modifiedAt = clock.millis() - n,
                addedAt = clock.millis() - n,
                openedAt = 0,
                mimeType = "text/plain",
            )
        }
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = HomeUiState(
                        tab = HomeTab.RECENT,
                        groups = listOf(
                            RecentGroup(RecentPeriod.YESTERDAY, yesterdayFiles),
                            RecentGroup(RecentPeriod.THIS_WEEK, listOf(second)),
                        ),
                    ),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithText("Yesterday").assertIsDisplayed()
        val headerTopAtLaunch = composeRule.onNodeWithText("Yesterday")
            .getUnclippedBoundsInRoot().top.value

        composeRule.onNodeWithTag("home-list").requestFocus()
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.DirectionDown) }

        composeRule.onNodeWithText("y1.txt").assertIsSelected()
        composeRule.onNodeWithText("Yesterday").assertIsDisplayed()
        val headerTopAfterDown = composeRule.onNodeWithText("Yesterday")
            .getUnclippedBoundsInRoot().top.value
        assertEquals(headerTopAtLaunch, headerTopAfterDown, 0.5f)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h480dp")
    fun movingDownOntoAPartlyVisibleRowKeepsTheViewportPinned() {
        val yesterdayFiles = listOf(first) + (1..7).map { n ->
            RecentFile(
                path = "/storage/y$n.txt",
                name = "y$n.txt",
                size = 1,
                modifiedAt = clock.millis() - n,
                addedAt = clock.millis() - n,
                openedAt = 0,
                mimeType = "text/plain",
            )
        }
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = HomeUiState(
                        tab = HomeTab.RECENT,
                        groups = listOf(
                            RecentGroup(RecentPeriod.YESTERDAY, yesterdayFiles),
                            RecentGroup(RecentPeriod.THIS_WEEK, listOf(second)),
                        ),
                    ),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithText("Yesterday").assertIsDisplayed()
        val headerTopAtLaunch = composeRule.onNodeWithText("Yesterday")
            .getUnclippedBoundsInRoot().top.value
        val listBottom = composeRule.onNodeWithTag("home-list").getUnclippedBoundsInRoot().bottom.value

        composeRule.onNodeWithTag("home-list").requestFocus()
        repeat(2) {
            composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.DirectionDown) }
        }
        composeRule.onNodeWithText("y2.txt").assertIsSelected()
        val nextRow = composeRule.onNodeWithText("y3.txt").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected y3.txt to be only partly visible, bottom ${nextRow.bottom} vs $listBottom",
            nextRow.bottom.value > listBottom + 0.5f,
        )

        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.DirectionDown) }

        composeRule.onNodeWithText("y3.txt").assertIsSelected()
        composeRule.onNodeWithText("Yesterday").assertIsDisplayed()
        val headerTopAfterDown = composeRule.onNodeWithText("Yesterday")
            .getUnclippedBoundsInRoot().top.value
        assertEquals(headerTopAtLaunch, headerTopAfterDown, 0.5f)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h480dp")
    fun wrappingUpToTheLastRecentRowScrollsItClearOfTheHintBar() {
        val files = (1..7).map { n ->
            RecentFile(
                path = "/storage/r$n.txt",
                name = "r$n.txt",
                size = 1,
                modifiedAt = clock.millis() - n,
                addedAt = clock.millis() - n,
                openedAt = 0,
                mimeType = "text/plain",
            )
        }
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = HomeUiState(
                        tab = HomeTab.RECENT,
                        groups = listOf(RecentGroup(RecentPeriod.TODAY, files)),
                    ),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithText(files.first().name).assertIsSelected()
        composeRule.onNodeWithTag("home-list").requestFocus()
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.DirectionUp) }

        composeRule.onNodeWithText(files.last().name).assertIsSelected()
        assertFocusedRowFitsInsideTheList(files.last().name)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h480dp")
    fun jumpingToTheLastShortcutRowScrollsItClearOfTheHintBar() {
        val shortcuts = (1..7).map { n ->
            StorageShortcut(label = "Folder $n", path = "/storage/folder$n")
        }
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = HomeUiState(
                        tab = HomeTab.FILES,
                        folderPath = null,
                        shortcuts = shortcuts,
                    ),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithTag("home-list").requestFocus()
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.Seven) }

        composeRule.onNodeWithText(shortcuts.last().label).assertIsSelected()
        assertFocusedRowFitsInsideTheList(shortcuts.last().label)
    }

    private fun assertFocusedRowFitsInsideTheList(name: String) {
        val list = composeRule.onNodeWithTag("home-list").getUnclippedBoundsInRoot()
        val focused = composeRule.onNode(hasText(name) and isSelected())
            .getUnclippedBoundsInRoot()
        assertTrue(
            "Focused row top ${focused.top} is above the list top ${list.top}",
            focused.top.value >= list.top.value - 0.5f,
        )
        assertTrue(
            "Focused row bottom ${focused.bottom} is below the list bottom ${list.bottom}",
            focused.bottom.value <= list.bottom.value + 0.5f,
        )
    }

    @Test
    fun rightSwitchesTabsAndStarOpensActionsForTheFocusedRow() {
        var tab: HomeTab? = null
        var actionPath: String? = null
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = recentState(),
                    onTabChange = { tab = it },
                    onOpenRecent = {},
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { path, _, _ -> actionPath = path },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithTag("home-list").requestFocus()
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.runOnIdle { assertEquals(HomeTab.FILES, tab) }

        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.Multiply) }
        composeRule.runOnIdle { assertEquals(first.path, actionPath) }
    }

    @Test
    fun numberKeysJumpPastSectionHeaders() {
        var openedPath: String? = null
        val shortcut = StorageShortcut(label = "Downloads", path = "/storage/Downloads")
        val storage = StorageRoot(id = "primary", label = "Phone storage", path = "/storage", removable = false)
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = HomeUiState(
                        tab = HomeTab.FILES,
                        folderPath = null,
                        shortcuts = listOf(shortcut),
                        roots = listOf(storage),
                    ),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = {},
                    onOpenLocation = { openedPath = it },
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithTag("home-list").requestFocus()
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.Two) }
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.DirectionCenter) }

        composeRule.runOnIdle { assertEquals(storage.path, openedPath) }
    }

    @Test
    fun everyHintTapsTheSameActionAsItsHardwareShortcut() {
        var opened: RecentFile? = null
        var actionPath: String? = null
        var searchScope: String? = "unset"
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = recentState(),
                    onTabChange = {},
                    onOpenRecent = { opened = it },
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { path, _, _ -> actionPath = path },
                    onSearch = { searchScope = it },
                    onBack = {},
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithTag("hint-#").performClick()
        composeRule.runOnIdle { assertEquals(null, searchScope) }
        composeRule.onNodeWithTag("hint-✱").performClick()
        composeRule.runOnIdle { assertEquals(first.path, actionPath) }
        composeRule.onNodeWithTag("hint-◀▶").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-1-9").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-Back").assertDoesNotExist()

        composeRule.onNodeWithTag("hint-Call").performClick()
        composeRule.runOnIdle { assertEquals(first, opened) }
        composeRule.onNodeWithText("one.txt").assertIsSelected()
    }

    @Test
    fun selectionModeShowsBackClearHint() {
        var cleared = 0
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = recentState().copy(
                        selectionMode = true,
                        selection = setOf(first.path),
                    ),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    onBack = { cleared++ },
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithText("Clear").assertIsDisplayed()
        composeRule.onNodeWithTag("hint-Back").performClick()
        composeRule.runOnIdle { assertEquals(1, cleared) }
    }

    @Test
    fun recentTabDoesNotShowAStaleFilesFolderPath() {
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = recentState().copy(
                        tab = HomeTab.RECENT,
                        folderPath = "/storage/emulated/0/Download",
                    ),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithText("/storage/emulated/0/Download").assertDoesNotExist()
    }

    @Test
    fun pickerSingleStarHintNamesTheFocusedFile() {
        var target: String? = null
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = recentState().copy(
                        picker = PickerRequest(isPicker = true, mimeTypes = listOf("text/plain")),
                    ),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { path, _, _ -> target = path },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithText("one.txt").assertIsSelected()
        composeRule.onNodeWithTag("hint-✱").performClick()
        composeRule.runOnIdle { assertEquals(first.path, target) }
    }

    @Test
    fun pickerMultiSelectNavigatesIntoFoldersInsteadOfSelectingThem() {
        val folder = FileEntry(
            path = "/storage/Child",
            name = "Child",
            isDirectory = true,
            size = 0,
            modifiedAt = 0,
            addedAt = 0,
            mimeType = "vnd.android.document/directory",
            isHidden = false,
        )
        var opened: FileEntry? = null
        var toggled: String? = null
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = HomeUiState(
                        tab = HomeTab.FILES,
                        folderPath = "/storage",
                        folder = listOf(folder),
                        selectionMode = true,
                        picker = PickerRequest(isPicker = true, allowMultiple = true),
                    ),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = { opened = it },
                    onOpenLocation = {},
                    onToggleSelection = { toggled = it },
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithTag("home-list").requestFocus()
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.DirectionCenter) }

        composeRule.runOnIdle { assertEquals(folder, opened) }
        composeRule.runOnIdle { assertEquals(null, toggled) }
    }

    @Test
    fun callHintSaysOpenWhenCallOpensTheFocusedFile() {
        var opened: RecentFile? = null
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = recentState(),
                    onTabChange = {},
                    onOpenRecent = { opened = it },
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        assertCallHint("Open")
        composeRule.onNodeWithTag("hint-Call").performClick()
        composeRule.runOnIdle { assertEquals(first, opened) }
    }

    @Test
    fun callHintSaysSelectWhenCallSelectsTheFocusedFileInAPicker() {
        val file = fileEntry("note.txt", isDirectory = false)
        var opened: FileEntry? = null
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = folderState(file).copy(picker = PickerRequest(isPicker = true)),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = { opened = it },
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        assertCallHint("Select")
        composeRule.onNodeWithTag("hint-Call").performClick()
        composeRule.runOnIdle { assertEquals(file, opened) }
    }

    @Test
    fun callHintSaysOpenFolderWhenCallOpensTheFocusedPickerFolder() {
        val folder = fileEntry("Child", isDirectory = true)
        var opened: FileEntry? = null
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = folderState(folder).copy(picker = PickerRequest(isPicker = true)),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = { opened = it },
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        assertCallHint("Open folder")
        composeRule.onNodeWithTag("hint-Call").performClick()
        composeRule.runOnIdle { assertEquals(folder, opened) }
    }

    @Test
    fun callHintSaysActionsWhenCallRunsSelectionActions() {
        var actions = 0
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = recentState().copy(
                        selectionMode = true,
                        selection = setOf(first.path),
                    ),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = { actions++ },
                    onDeliverSelection = {},
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        assertCallHint("Actions")
        composeRule.onNodeWithTag("hint-Call").performClick()
        composeRule.runOnIdle { assertEquals(1, actions) }
    }

    @Test
    fun callHintSaysReturnWhenCallDeliversAMultiPickerSelection() {
        var delivered = 0
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = recentState().copy(
                        selectionMode = true,
                        selection = setOf(first.path),
                        picker = PickerRequest(isPicker = true, allowMultiple = true),
                    ),
                    onTabChange = {},
                    onOpenRecent = {},
                    onOpenEntry = {},
                    onOpenLocation = {},
                    onToggleSelection = {},
                    onSelectionActions = {},
                    onDeliverSelection = { delivered++ },
                    onActions = { _, _, _ -> },
                    onSearch = {},
                    clock = clock,
                )
            }
        }

        assertCallHint("Return")
        composeRule.onNodeWithTag("hint-Call").performClick()
        composeRule.runOnIdle { assertEquals(1, delivered) }
    }

    @Test
    fun errorsArePersistentContentNotAnEmptyFolder() {
        composeRule.setContent {
            FilesTheme {
                HomeScreen(
                    state = HomeUiState(tab = HomeTab.FILES, errorText = "This folder cannot be read"),
                    onTabChange = {}, onOpenRecent = {}, onOpenEntry = {}, onOpenLocation = {},
                    onToggleSelection = {}, onSelectionActions = {}, onDeliverSelection = {},
                    onActions = { _, _, _ -> }, onSearch = {}, clock = clock,
                )
            }
        }

        composeRule.onNodeWithText("This folder cannot be read").assertIsDisplayed()
        composeRule.onNodeWithText("This folder is empty").assertDoesNotExist()
    }

    private fun assertCallHint(label: String) {
        composeRule.onNodeWithTag("hint-Call").assert(hasText(label))
    }

    private fun folderState(entry: FileEntry) = HomeUiState(
        tab = HomeTab.FILES,
        folderPath = "/storage",
        folder = listOf(entry),
    )

    private fun fileEntry(name: String, isDirectory: Boolean) = FileEntry(
        path = "/storage/$name",
        name = name,
        isDirectory = isDirectory,
        size = 0,
        modifiedAt = 0,
        addedAt = 0,
        mimeType = if (isDirectory) "vnd.android.document/directory" else "text/plain",
        isHidden = false,
    )

    private fun recentState() = HomeUiState(
        tab = HomeTab.RECENT,
        groups = listOf(RecentGroup(RecentPeriod.TODAY, listOf(first, second))),
    )
}
