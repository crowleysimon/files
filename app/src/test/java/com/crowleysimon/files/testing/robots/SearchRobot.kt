package com.crowleysimon.files.testing.robots

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** Layer-4 robot for the Search screen, its results list, hints, and pre-IME filtering. */
class SearchRobot internal constructor(private val app: FilesActivityRobot) {
    fun awaitField() = app.awaitTag(SEARCH_FIELD)

    fun assertFieldAbsent() = app.assertTagAbsent(SEARCH_FIELD)

    fun openWithPound() {
        app.home.focus()
        app.dispatchHardware(KeyEvent.KEYCODE_POUND)
        awaitField()
    }

    fun openFromHint() {
        app.clickTag("hint-#")
        awaitField()
    }

    fun enterQuery(query: String) = app.typeText(SEARCH_FIELD, query)

    fun moveDownToResults() = app.pressKey(Key.DirectionDown, SEARCH_FIELD)

    fun clickResultsHint() = app.clickTag("hint-▼")

    fun focusResults() = app.focusTag(SEARCH_RESULTS)

    fun openFocusedResult() = app.pressKey(Key.DirectionCenter, SEARCH_RESULTS)

    fun openActionsForSelectedResultWithHint() {
        app.clickTag("hint-✱")
        app.actions.awaitOpen()
    }

    fun clickBackHint() = app.clickTag("hint-Back")

    fun assertQuery(expected: String) = assertEquals(expected, app.editableText(SEARCH_FIELD))

    fun assertQueryContains(expected: String) = app.assertTagTextContains(SEARCH_FIELD, expected)

    fun assertNormalModeActionsAvailable() {
        app.assertTextExists("Actions")
        app.assertTextAbsent("Details")
    }

    fun assertResultFocusRestored(selectedEntry: String) {
        app.home.assertEntrySelected(selectedEntry)
        app.assertTagFocused(SEARCH_RESULTS)
        app.assertTagNotFocused(SEARCH_FIELD)
        app.assertTagExists("hint-✱")
        app.assertTextExists("Actions")
        app.assertTagAbsent("hint-OK")
    }

    fun assertSystemShortcutsConsumed(expectedQuery: String) {
        listOf(
            KeyEvent.KEYCODE_CALL,
            KeyEvent.KEYCODE_STAR,
            KeyEvent.KEYCODE_POUND,
        ).forEach { keyCode ->
            listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { action ->
                assertTrue(
                    "$keyCode action $action with the search field focused must be consumed before the IME",
                    app.dispatchBeforeIme(keyCode, action),
                )
                app.assertTagFocused(SEARCH_FIELD)
                assertQuery(expectedQuery)
            }
        }
    }

    fun assertKeypadDigitsConsumed(digits: List<Int>, expectedQuery: String) {
        digits.forEach { keyCode ->
            listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { action ->
                assertTrue(
                    "$keyCode action $action with the search field focused must be consumed before the IME",
                    app.dispatchBeforeIme(keyCode, action),
                )
                app.assertTagFocused(SEARCH_FIELD)
            }
        }
        assertQuery(expectedQuery)
    }

    private companion object {
        const val SEARCH_FIELD = "search-field"
        const val SEARCH_RESULTS = "search-results"
    }
}
