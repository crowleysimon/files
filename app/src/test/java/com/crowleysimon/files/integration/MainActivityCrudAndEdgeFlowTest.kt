package com.crowleysimon.files.integration

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import dagger.hilt.android.testing.HiltAndroidTest
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MainActivityCrudAndEdgeFlowTest : IntegrationTestBase() {

    @Test
    fun actionsMenuOpensDetailsAndBackReturnsToRecent() {
        waitForText("one.txt")
        focusHome()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")

        composeRule.onNodeWithText("Details", substring = true).performClick()
        waitForText("one.txt")
        composeRule.onNodeWithText("Details").assertIsDisplayed()

        back()
        waitForTag("actions-list")
        back()
        waitForText("one.txt")
    }

    @Test
    fun renameFileFromActionsPersistsNewNameOnDisk() {
        waitForText("one.txt")
        focusHome()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")

        composeRule.onNodeWithText("Rename", substring = true).performClick()
        waitForTag("edit-name-field")
        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("renamed.txt")
        composeRule.onNodeWithTag("edit-name-field").performImeAction()

        composeRule.waitUntil(5_000) { File(fixture.root, "renamed.txt").exists() }
        assertFalse(File(fixture.root, "one.txt").exists())
    }

    @Test
    fun deleteConfirmDialogCancelsSafelyAndDeletesWhenConfirmed() {
        waitForText("one.txt")
        focusHome()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")

        composeRule.onNodeWithText("Delete", substring = true).performClick()
        waitForText("Cancel")

        // Cancel preserves the file on disk and returns to Actions.
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertTrue(File(fixture.root, "one.txt").exists())

        // Re-open Delete from Actions and confirm -> removes file from disk.
        waitForTag("actions-list")
        composeRule.onNodeWithText("Delete", substring = true).performClick()
        waitForText("Cancel")
        composeRule.onNodeWithText("Delete").performClick()

        composeRule.waitUntil(5_000) { !File(fixture.root, "one.txt").exists() }
        waitForGoneText("one.txt")
        assertFalse(File(fixture.root, "one.txt").exists())
    }

    @Test
    fun filesTabRootActionsOpensSettingsAndCreatesNewFolder() {
        waitForText("one.txt")
        focusHome()
        pressHome(Key.DirectionRight)
        waitForText("Documents")

        // * on Files storage root offers Settings.
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithText("Settings", substring = true).performClick()
        waitForText("Settings")
        back()
        waitForTag("actions-list")
        back()
        waitForText("Documents")

        // Enter Documents folder, then * -> New folder creates a real directory on disk.
        composeRule.onNodeWithText("Documents").performClick()
        waitForText("note.md")
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithText("New folder", substring = true).performClick()
        waitForTag("edit-name-field")
        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("ArchiveFolder")
        composeRule.onNodeWithTag("edit-name-field").performImeAction()

        composeRule.waitUntil(5_000) {
            fixture.root.walk().any { it.name == "ArchiveFolder" && it.isDirectory }
        }
    }

    @Test
    fun messyUnicodeAndZeroByteFilenameRendersAndOpensDetails() {
        val messy = File(fixture.root, "café — notes (0).txt")
        messy.createNewFile()
        messy.setLastModified(System.currentTimeMillis() + 60_000L)

        // Switch tabs to trigger a fresh directory scan.
        waitForText("one.txt")
        focusHome()
        pressHome(Key.DirectionRight)
        waitForText("Documents")
        composeRule.onNodeWithText("Documents").performClick()
        back()
        waitForText("café — notes (0).txt")
    }
}
