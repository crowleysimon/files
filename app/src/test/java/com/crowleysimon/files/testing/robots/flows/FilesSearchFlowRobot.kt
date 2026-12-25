package com.crowleysimon.files.testing.robots.flows

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.ScreenRobot
import com.crowleysimon.files.testing.robots.integration.FilesHomeRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** Search field, result-list, hint, and pre-IME behavior on the real activity. */
class FilesSearchFlowRobot(
    app: FilesActivityRobot,
    private val home: FilesHomeRobot,
) : ScreenRobot<FilesActivityRobot>(app) {
    fun openWithPoundKeyAfterFocusingHome() {
        home.focusFiles()
        driver.dispatchHardware(KeyEvent.KEYCODE_POUND)
        awaitField()
    }

    fun openFromHint() {
        clickTag("hint-#")
        awaitField()
    }

    fun awaitField() = awaitTag(SEARCH_FIELD)

    fun assertFieldAbsent() = assertTagAbsent(SEARCH_FIELD)

    fun enterQuery(query: String) = typeText(SEARCH_FIELD, query)

    fun moveDownToResults() = pressKey(Key.DirectionDown, SEARCH_FIELD)

    fun clickResultsHint() = clickTag("hint-▼")

    fun focusResults() = focusTag(SEARCH_RESULTS)

    fun openFocusedResult() = pressKey(Key.DirectionCenter, SEARCH_RESULTS)

    fun openActionsForSelectedResultUsingHint() {
        clickTag("hint-✱")
        awaitTag("actions-list")
    }

    fun clickBackHint() = clickTag("hint-Back")

    fun assertQuery(text: String) = assertEquals(text, driver.editableText(SEARCH_FIELD))

    fun assertQueryContains(text: String) = assertTagTextContains(SEARCH_FIELD, text)

    fun assertNormalModeActionsAvailable() {
        assertTextExists("Actions")
        assertTextAbsent("Details")
    }

    fun assertActionOptionsIncludeRenameAndDetails() {
        assertTextExists("Rename", substring = true)
        assertTextExists("Details", substring = true)
    }

    fun assertResultFocusRestored() {
        home.assertFileSelected("note.md")
        assertTagFocused(SEARCH_RESULTS)
        assertTagNotFocused(SEARCH_FIELD)
        assertTagExists("hint-✱")
        assertTextExists("Actions")
        assertTagAbsent("hint-OK")
    }

    fun assertSystemShortcutsAreConsumedAndLeaveQueryAlone() {
        listOf(
            KeyEvent.KEYCODE_CALL,
            KeyEvent.KEYCODE_STAR,
            KeyEvent.KEYCODE_POUND,
        ).forEach { keyCode ->
            listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { action ->
                assertTrue(
                    "$keyCode action $action with the search field focused must be consumed before the IME",
                    driver.dispatchBeforeIme(keyCode, action),
                )
                assertTagFocused(SEARCH_FIELD)
                assertEquals("note", driver.editableText(SEARCH_FIELD))
            }
        }
    }

    fun assertKeypadDigitsAreConsumedAndStayDigits() {
        listOf(
            KeyEvent.KEYCODE_8,
            KeyEvent.KEYCODE_3,
        ).forEach { keyCode ->
            listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { action ->
                assertTrue(
                    "$keyCode action $action with the search field focused must be consumed before the IME",
                    driver.dispatchBeforeIme(keyCode, action),
                )
                assertTagFocused(SEARCH_FIELD)
            }
        }
        assertEquals("note83", driver.editableText(SEARCH_FIELD))
    }

    private companion object {
        const val SEARCH_FIELD = "search-field"
        const val SEARCH_RESULTS = "search-results"
    }
}
