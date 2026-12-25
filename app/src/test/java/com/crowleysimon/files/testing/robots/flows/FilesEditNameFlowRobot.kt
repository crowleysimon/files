package com.crowleysimon.files.testing.robots.flows

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.ScreenRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** The real edit-name field, its numbered-key submission, and pre-IME filtering. */
class FilesEditNameFlowRobot(app: FilesActivityRobot) : ScreenRobot<FilesActivityRobot>(app) {
    fun awaitField() = awaitTag(EDIT_NAME_FIELD)

    fun awaitValidationError(message: String) = awaitText(message)

    fun typeName(name: String) = typeText(EDIT_NAME_FIELD, name)

    fun replaceName(name: String) = replaceText(EDIT_NAME_FIELD, name)

    fun submit() = pressKey(Key.DirectionCenter, EDIT_NAME_FIELD)

    fun clickDownHint() = clickTag("hint-▼")

    fun clickOkHint() = clickTag("hint-OK")

    fun assertFocused() = assertTagFocused(EDIT_NAME_FIELD)

    fun assertSaveFocused() = assertTagFocused("edit-name-save")

    fun assertName(name: String) = assertEquals(name, driver.editableText(EDIT_NAME_FIELD))

    fun assertSystemShortcutsAreConsumedAndLeaveNameAlone() {
        listOf(
            KeyEvent.KEYCODE_CALL,
            KeyEvent.KEYCODE_STAR,
            KeyEvent.KEYCODE_POUND,
        ).forEach { keyCode ->
            listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { action ->
                assertTrue(
                    "$keyCode action $action with the rename field focused must be consumed before the IME",
                    driver.dispatchBeforeIme(keyCode, action),
                )
                assertFocused()
                assertName("note.md")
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
                    "$keyCode action $action with the rename field focused must be consumed before the IME",
                    driver.dispatchBeforeIme(keyCode, action),
                )
                assertFocused()
            }
        }
        assertName("83")
    }

    private companion object {
        const val EDIT_NAME_FIELD = "edit-name-field"
    }
}
