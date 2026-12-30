package com.crowleysimon.files.testing.robots

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** Layer-4 robot for the Rename and New-folder EditName screen. */
class EditNameRobot internal constructor(private val app: FilesActivityRobot) {
    fun awaitField() = app.awaitTag(EDIT_NAME_FIELD)

    fun awaitNewFolderDialog() = app.awaitText("New folder")

    fun awaitValidationError(message: String) = app.awaitText(message)

    fun typeName(name: String) = app.typeText(EDIT_NAME_FIELD, name)

    fun replaceName(name: String) = app.replaceText(EDIT_NAME_FIELD, name)

    fun submit() = app.pressKey(Key.DirectionCenter, EDIT_NAME_FIELD)

    fun replaceNameAndSubmit(name: String) {
        awaitField()
        replaceName(name)
        app.performImeAction(EDIT_NAME_FIELD)
    }

    fun clickDownHint() = app.clickTag("hint-▼")

    fun clickOkHint() = app.clickTag("hint-OK")

    fun assertFocused() = app.assertTagFocused(EDIT_NAME_FIELD)

    fun assertSaveFocused() = app.assertTagFocused("edit-name-save")

    fun assertName(expected: String) = assertEquals(expected, app.editableText(EDIT_NAME_FIELD))

    fun assertSystemShortcutsConsumed(expectedName: String) {
        listOf(
            KeyEvent.KEYCODE_CALL,
            KeyEvent.KEYCODE_STAR,
            KeyEvent.KEYCODE_POUND,
        ).forEach { keyCode ->
            listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { action ->
                assertTrue(
                    "$keyCode action $action with the rename field focused must be consumed before the IME",
                    app.dispatchBeforeIme(keyCode, action),
                )
                assertFocused()
                assertName(expectedName)
            }
        }
    }

    fun assertKeypadDigitsConsumed(digits: List<Int>, expectedName: String) {
        digits.forEach { keyCode ->
            listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { action ->
                assertTrue(
                    "$keyCode action $action with the rename field focused must be consumed before the IME",
                    app.dispatchBeforeIme(keyCode, action),
                )
                assertFocused()
            }
        }
        assertName(expectedName)
    }

    private companion object {
        const val EDIT_NAME_FIELD = "edit-name-field"
    }
}
