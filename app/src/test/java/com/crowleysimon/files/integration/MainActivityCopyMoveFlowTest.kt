package com.crowleysimon.files.integration

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MainActivityCopyMoveFlowTest : IntegrationTestBase() {

    @Test
    fun copyFileToAnotherFolderPreservesSourceAndWritesCopy() {
        waitForText("one.txt")
        openDocuments()

        // Focus note.md (item 2 in Documents: sub, note.md, report.txt) and open Actions -> Copy (5).
        focusHome()
        pressHome(Key.DirectionDown)
        composeRule.onNodeWithText("note.md").assertIsSelected()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Five) }

        // DestinationScreen starts in Documents. Go up to root, then enter Download.
        waitForText("Copy to")
        waitForText("sub")
        back()
        waitForText("Download")

        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.waitForIdle()
        // Rows in root: 0=Copy here, 1=New folder, 2=Documents, 3=Download.
        pressDestination(Key.DirectionDown)
        pressDestination(Key.DirectionDown)
        pressDestination(Key.DirectionDown)
        pressDestination(Key.DirectionCenter)
        waitForText("No folders here")

        // Confirm Copy here with hardware Call key.
        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.waitForIdle()
        pressDestination(Key.Call)

        waitForText("Changed 1 item")
        composeRule.onNodeWithTag("operation-screen").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("operation-screen").performKeyInput { pressKey(Key.DirectionCenter) }

        waitForText("note.md")
        assertTrue(fixture.note.isFile)
        val copied = fixture.file("Download/note.md")
        assertTrue(copied.isFile)
        assertEquals("# note", copied.readText())
    }

    @Test
    fun moveFileIntoNewFolderCreatedFromDestination() {
        waitForText("one.txt")
        openDocuments()

        // Focus report.txt (item 3 in Documents) and open Actions -> Move (6).
        focusHome()
        pressHome(Key.DirectionDown)
        pressHome(Key.DirectionDown)
        composeRule.onNodeWithText("report.txt").assertIsSelected()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Six) }

        waitForText("Move to")
        waitForText("sub")

        // Create a new folder directly from DestinationScreen via * key.
        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("destination-list").performKeyInput { pressKey(Key.Multiply) }
        waitForTag("edit-name-field")
        composeRule.onNodeWithTag("edit-name-field").performTextInput("MovedHere")
        composeRule.onNodeWithTag("edit-name-field").performKeyInput { pressKey(Key.DirectionCenter) }

        // Returns to DestinationScreen with MovedHere listed (sorted before sub).
        waitForText("Move to")
        waitForText("MovedHere")
        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.waitForIdle()
        // Rows: 0=Move here, 1=New folder, 2=MovedHere, 3=sub.
        pressDestination(Key.DirectionDown)
        pressDestination(Key.DirectionDown)
        pressDestination(Key.DirectionCenter)
        waitForText("No folders here")

        // Row 0 is Move here; confirm via DirectionCenter.
        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.waitForIdle()
        pressDestination(Key.DirectionCenter)

        waitForText("Changed 1 item")
        composeRule.onNodeWithTag("operation-screen").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("operation-screen").performKeyInput { pressKey(Key.DirectionCenter) }

        waitForText("MovedHere")
        assertFalse(fixture.report.exists())
        val moved = fixture.file("Documents/MovedHere/report.txt")
        assertTrue(moved.isFile)
        assertEquals("report", moved.readText())
    }

    @Test
    fun copyFolderIntoItselfIsRefusedAndBlocksCall() {
        waitForText("one.txt")
        openDocuments()

        // Focus sub (item 1 in Documents, a directory) and open Actions -> Copy (4 for directories).
        focusHome()
        composeRule.onNodeWithText("sub").assertIsSelected()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Four) }

        waitForText("Copy to")
        waitForText("sub")

        // Enter sub: copying sub into sub is refused.
        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.waitForIdle()
        // Rows: 0=Copy here, 1=New folder, 2=sub.
        pressDestination(Key.DirectionDown)
        pressDestination(Key.DirectionDown)
        pressDestination(Key.DirectionCenter)

        waitForText("A folder cannot be copied into itself")
        composeRule.onNodeWithText("Copy here").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-Call").assertDoesNotExist()

        // Pressing Call while refused must not start an operation.
        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("destination-list").performKeyInput { pressKey(Key.Call) }
        composeRule.onNodeWithTag("operation-screen").assertDoesNotExist()
        composeRule.onNodeWithText("A folder cannot be copied into itself").assertIsDisplayed()

        // Back goes up to Documents where Copy here is allowed again, then up to root, then exits.
        back()
        waitForTag("hint-Call")
        back()
        waitForText("Download")
        back()
        waitForTag("actions-list")
        back()
        waitForText("note.md")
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
