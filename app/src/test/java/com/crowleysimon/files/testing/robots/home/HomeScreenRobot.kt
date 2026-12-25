package com.crowleysimon.files.testing.robots.home

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.RecentFile
import com.crowleysimon.files.domain.RecentGroup
import com.crowleysimon.files.domain.RecentPeriod
import com.crowleysimon.files.testing.robots.ComposeRobot
import com.crowleysimon.files.ui.screens.home.HomeScreen
import com.crowleysimon.files.ui.screens.home.HomeTab
import com.crowleysimon.files.ui.screens.home.HomeUiState
import com.crowleysimon.files.ui.theme.FilesTheme
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** Isolated Home composition, including its real state objects and keyboard geometry. */
class HomeScreenRobot : ComposeRobot<ComposeContentTestRule>(createComposeRule()) {
    private val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)

    val first = RecentFile("/storage/one.txt", "one.txt", 1, clock.millis(), clock.millis(), 0, "text/plain")
    val second = RecentFile("/storage/two.txt", "two.txt", 1, clock.millis() - 1, clock.millis() - 1, 0, "text/plain")

    private var openedRecent: RecentFile? = null
    private var openedEntry: FileEntry? = null
    private var changedTab: HomeTab? = null
    private var actionPath: String? = null
    private var searchScope: String? = "unset"
    private var toggledPath: String? = null
    private var backCount = 0
    private var selectionActionsCount = 0
    private var deliverSelectionCount = 0

    fun render(state: HomeUiState, withBackHandler: Boolean = false) {
        setContent {
            FilesTheme {
                HomeScreen(
                    state = state,
                    onTabChange = { changedTab = it },
                    onOpenRecent = { openedRecent = it },
                    onOpenEntry = { openedEntry = it },
                    onOpenLocation = {},
                    onToggleSelection = { toggledPath = it },
                    onSelectionActions = { selectionActionsCount++ },
                    onDeliverSelection = { deliverSelectionCount++ },
                    onActions = { path, _, _ -> actionPath = path },
                    onSearch = { searchScope = it },
                    onBack = if (withBackHandler) ({ backCount++ }) else null,
                    clock = clock,
                )
            }
        }
    }

    fun recentState(files: List<RecentFile> = listOf(first, second)) = HomeUiState(
        tab = HomeTab.RECENT,
        groups = listOf(RecentGroup(RecentPeriod.TODAY, files)),
    )

    fun yesterdayState(): HomeUiState {
        val yesterdayFiles = listOf(first) + recentFiles("y")
        return HomeUiState(
            tab = HomeTab.RECENT,
            groups = listOf(
                RecentGroup(RecentPeriod.YESTERDAY, yesterdayFiles),
                RecentGroup(RecentPeriod.THIS_WEEK, listOf(second)),
            ),
        )
    }

    fun recentFiles(prefix: String) = (1..7).map { n ->
        RecentFile(
            path = "/storage/$prefix$n.txt",
            name = "$prefix$n.txt",
            size = 1,
            modifiedAt = clock.millis() - n,
            addedAt = clock.millis() - n,
            openedAt = 0,
            mimeType = "text/plain",
        )
    }

    fun fileEntry(name: String, isDirectory: Boolean) = FileEntry(
        path = "/storage/$name",
        name = name,
        isDirectory = isDirectory,
        size = 0,
        modifiedAt = 0,
        addedAt = 0,
        mimeType = if (isDirectory) "vnd.android.document/directory" else "text/plain",
        isHidden = false,
    )

    fun focusList() = focusTag(HOME_LIST)

    fun moveDown(times: Int = 1) {
        repeat(times) { pressKey(Key.DirectionDown, HOME_LIST) }
    }

    fun moveUp() = pressKey(Key.DirectionUp, HOME_LIST)

    fun moveRight() = pressKey(Key.DirectionRight, HOME_LIST)

    fun openFocusedRow() = pressKey(Key.DirectionCenter, HOME_LIST)

    fun openFocusedRowActions() = pressKey(Key.Multiply, HOME_LIST)

    fun jumpToSecondRow() = pressKey(Key.Two, HOME_LIST)

    fun jumpToSeventhRow() = pressKey(Key.Seven, HOME_LIST)

    fun clickSearchHint() = clickTag("hint-#")

    fun clickActionsHint() = clickTag("hint-✱")

    fun clickCallHint() = clickTag("hint-Call")

    fun clickBackHint() = clickTag("hint-Back")

    fun assertRowDisplayed(name: String) = assertTextDisplayed(name)

    fun assertRowSelected(name: String) = assertTextSelected(name)

    fun assertCallHint(label: String) {
        composeRule.onNodeWithTag("hint-Call").assert(hasText(label))
    }

    fun headerTop(name: String): Float = composeRule.onNodeWithText(name)
        .getUnclippedBoundsInRoot().top.value

    fun listBottom(): Float = composeRule.onNodeWithTag(HOME_LIST)
        .getUnclippedBoundsInRoot().bottom.value

    fun assertRowOnlyPartlyVisible(name: String, listBottom: Float) {
        val nextRow = composeRule.onNodeWithText(name).getUnclippedBoundsInRoot()
        assertTrue(
            "Expected $name to be only partly visible, bottom ${nextRow.bottom} vs $listBottom",
            nextRow.bottom.value > listBottom + 0.5f,
        )
    }

    fun assertFocusedRowFitsInsideTheList(name: String) {
        val list = composeRule.onNodeWithTag(HOME_LIST).getUnclippedBoundsInRoot()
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

    fun assertOpenedRecent(expected: RecentFile?) {
        runOnIdle { assertEquals(expected, openedRecent) }
    }

    fun assertOpenedEntry(expected: FileEntry?) {
        runOnIdle { assertEquals(expected, openedEntry) }
    }

    fun assertChangedTab(expected: HomeTab?) {
        runOnIdle { assertEquals(expected, changedTab) }
    }

    fun assertActionPath(expected: String?) {
        runOnIdle { assertEquals(expected, actionPath) }
    }

    fun assertSearchScope(expected: String?) {
        runOnIdle { assertEquals(expected, searchScope) }
    }

    fun assertToggledPath(expected: String?) {
        runOnIdle { assertEquals(expected, toggledPath) }
    }

    fun assertBackCount(expected: Int) {
        runOnIdle { assertEquals(expected, backCount) }
    }

    fun assertSelectionActionsCount(expected: Int) {
        runOnIdle { assertEquals(expected, selectionActionsCount) }
    }

    fun assertDeliverSelectionCount(expected: Int) {
        runOnIdle { assertEquals(expected, deliverSelectionCount) }
    }

    private companion object {
        const val HOME_LIST = "home-list"
    }
}
