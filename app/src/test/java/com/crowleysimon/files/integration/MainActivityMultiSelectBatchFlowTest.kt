package com.crowleysimon.files.integration

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.requestFocus
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MainActivityMultiSelectBatchFlowTest : IntegrationTestBase() {

    @Test
    fun selectMultipleFilesAndBatchDeleteRemovesAllSelectedAndClearsMode() {
        waitForText("one.txt")
        openDocuments()

        // Focus note.md (item 2) -> * -> Select (4 for a file).
        focusHome()
        pressHome(Key.Two)
        composeRule.onNodeWithText("note.md").assertIsSelected()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Four) }

        waitForSubstring("1 selected")

        // Move down to report.txt and toggle it with Center.
        focusHome()
        pressHome(Key.DirectionDown)
        pressHome(Key.DirectionCenter)
        waitForSubstring("2 selected")

        // Hardware Call in selection mode opens selection Actions; Delete is item 3.
        dispatchHardware(KeyEvent.KEYCODE_CALL)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Three) }

        waitForSubstring("Delete 2 items?")
        composeRule.onNodeWithTag("confirm-action").performClick()

        waitForText("Changed 2 items")
        composeRule.onNodeWithTag("operation-screen").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("operation-screen").performKeyInput { pressKey(Key.DirectionCenter) }

        waitForText("sub")
        waitForGoneSubstring("2 selected")
        assertFalse(fixture.note.exists())
        assertFalse(fixture.report.exists())
        assertTrue(fixture.sub.isDirectory)
    }

    @Test
    fun selectAllAndBatchCopyCopiesAllVisibleItemsToDestination() {
        waitForText("one.txt")
        openDocuments()

        // Enter selection mode on note.md.
        focusHome()
        pressHome(Key.Two)
        composeRule.onNodeWithText("note.md").assertIsSelected()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Four) }
        waitForSubstring("1 selected")

        // Open selection Actions (1 selected -> 1=Copy, 2=Move, 3=Delete, 4=Details, 5=Select all).
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Five) }
        waitForSubstring("3 selected")

        // Open selection Actions via Call -> Copy (1).
        dispatchHardware(KeyEvent.KEYCODE_CALL)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.One) }

        // Navigate up to root and into Download.
        waitForText("Copy to")
        waitForText("sub")
        back()
        waitForText("Download")
        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.waitForIdle()
        pressDestination(Key.DirectionDown)
        pressDestination(Key.DirectionDown)
        pressDestination(Key.DirectionDown)
        pressDestination(Key.DirectionCenter)
        waitForText("No folders here")

        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.waitForIdle()
        pressDestination(Key.DirectionCenter)

        try {
            waitForText("Changed 3 items")
        } catch (failure: Throwable) {
            // Include the actual UI and saved journal in the assertion since
            // Robolectric may suppress Compose logging and stderr.
            val ui = composeRule.onRoot(useUnmergedTree = true).printToString()
            var journal = ""
            listOf("file_operations", "file_operation_entries", "selection_payloads").forEach { table ->
                journal += "$table:\n"
                database.openHelper.readableDatabase.query("SELECT * FROM $table", emptyArray()).use {
                    while (it.moveToNext()) {
                        journal += (0 until it.columnCount).joinToString("|") { index -> it.getString(index).orEmpty() } + "\n"
                    }
                }
            }
            throw AssertionError("Live UI:\n$ui\nSaved journal:\n$journal", failure)
        }
        composeRule.onNodeWithTag("operation-screen").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("operation-screen").performKeyInput { pressKey(Key.DirectionCenter) }

        waitForText("note.md")
        waitForGoneSubstring("3 selected")
        assertTrue(fixture.file("Download/note.md").isFile)
        assertTrue(fixture.file("Download/report.txt").isFile)
        assertTrue(fixture.file("Download/sub").isDirectory)
        assertTrue(fixture.note.isFile)
        assertTrue(fixture.report.isFile)
        assertTrue(fixture.sub.isDirectory)
    }

    @Test
    fun backClearsSelectionBeforeNavigatingUpAndClearSelectionActionWorks() {
        waitForText("one.txt")
        openDocuments()

        // Enter selection mode on note.md.
        focusHome()
        pressHome(Key.Two)
        composeRule.onNodeWithText("note.md").assertIsSelected()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Four) }
        waitForSubstring("1 selected")

        // First Back exits selection mode without leaving Documents.
        back()
        waitForGoneSubstring("1 selected")
        waitForText("note.md")

        // Re-enter selection mode and clear via selection Actions -> Clear selection (6 for 1 item).
        focusHome()
        pressHome(Key.Two)
        composeRule.onNodeWithText("note.md").assertIsSelected()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Four) }
        waitForSubstring("1 selected")

        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Six) }
        waitForGoneSubstring("1 selected")
        waitForText("note.md")

        // Now Back navigates up to root.
        back()
        waitForText("archive.zip")
    }

    private fun waitForSubstring(text: String) {
        composeRule.waitUntilExactlyOneExists(hasText(text, substring = true), timeoutMillis = 5_000)
    }

    private fun waitForGoneSubstring(text: String) {
        composeRule.waitUntilDoesNotExist(hasText(text, substring = true), timeoutMillis = 5_000)
    }

    private fun pressDestination(key: Key) {
        composeRule.onNodeWithTag("destination-list").performKeyInput { pressKey(key) }
        composeRule.waitForIdle()
    }

    private fun openDocuments() {
        focusHome()
        pressHome(Key.DirectionRight)
        waitForText("Documents")
        pressHome(Key.Two)
        pressHome(Key.DirectionCenter)
        waitForText("note.md")
    }
}
