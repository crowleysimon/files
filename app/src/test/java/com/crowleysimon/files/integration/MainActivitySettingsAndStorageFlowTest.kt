package com.crowleysimon.files.integration

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import dagger.hilt.android.testing.HiltAndroidTest
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MainActivitySettingsAndStorageFlowTest : IntegrationTestBase() {

    @Test
    fun showHiddenToggleRevealsDotfilePersistsAcrossRecreationAndHidesAgain() {
        val hidden = File(fixture.documents, ".secret.txt").apply { writeText("top secret") }
        assertTrue(hidden.isFile)

        waitForText("one.txt")
        openDocuments()
        composeRule.onNodeWithText(".secret.txt").assertDoesNotExist()

        // Navigate back to Files root and open Settings via * -> 5.
        back()
        waitForText("archive.zip")
        back()
        waitForText("Documents")
        openSettingsFromFilesRoot()

        // Settings rows: 0=Sort, 1=Order, 2=Hidden files.
        composeRule.onNodeWithTag("settings-list").requestFocus()
        composeRule.waitForIdle()
        pressSettings(Key.DirectionDown)
        pressSettings(Key.DirectionDown)
        pressSettings(Key.DirectionRight)
        waitForRow("Hidden files: Shown")

        // Return to Documents: .secret.txt should now be visible.
        back()
        waitForTag("actions-list")
        back()
        waitForText("Documents")
        focusHome()
        pressHome(Key.Two)
        pressHome(Key.DirectionCenter)
        waitForText(".secret.txt")

        // Recreate activity: real DataStore preserves showHidden = true.
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        waitForText(".secret.txt")

        // Toggle Hidden files back to Hidden and confirm dotfile disappears.
        back()
        waitForText("archive.zip")
        back()
        waitForText("Documents")
        openSettingsFromFilesRoot()
        composeRule.onNodeWithTag("settings-list").requestFocus()
        composeRule.waitForIdle()
        pressSettings(Key.DirectionDown)
        pressSettings(Key.DirectionDown)
        pressSettings(Key.DirectionLeft)
        waitForRow("Hidden files: Hidden")

        back()
        waitForTag("actions-list")
        back()
        waitForText("Documents")
        focusHome()
        pressHome(Key.Two)
        pressHome(Key.DirectionCenter)
        waitForText("note.md")
        composeRule.onNodeWithText(".secret.txt").assertDoesNotExist()
    }

    @Test
    fun sortOrderDescendingReversesFilesInFolder() {
        waitForText("one.txt")
        openDocuments()

        val ascNoteTop = composeRule.onNodeWithText("note.md").getUnclippedBoundsInRoot().top
        val ascReportTop = composeRule.onNodeWithText("report.txt").getUnclippedBoundsInRoot().top
        assertTrue("Expected note.md above report.txt in ascending order", ascNoteTop < ascReportTop)

        back()
        waitForText("archive.zip")
        back()
        waitForText("Documents")
        openSettingsFromFilesRoot()

        // Row 1 is Order: Ascending -> toggle to Descending with DirectionRight.
        composeRule.onNodeWithTag("settings-list").requestFocus()
        composeRule.waitForIdle()
        pressSettings(Key.DirectionDown)
        pressSettings(Key.DirectionRight)
        waitForRow("Order: Descending")

        back()
        waitForTag("actions-list")
        back()
        waitForText("Documents")
        focusHome()
        pressHome(Key.Two)
        pressHome(Key.DirectionCenter)
        waitForText("note.md")
        waitForText("report.txt")

        val descNoteTop = composeRule.onNodeWithText("note.md").getUnclippedBoundsInRoot().top
        val descReportTop = composeRule.onNodeWithText("report.txt").getUnclippedBoundsInRoot().top
        assertTrue("Expected report.txt above note.md in descending order", descReportTop < descNoteTop)
    }

    @Test
    fun hintBarStyleOffHidesHintBarAcrossScreensAndRestoresWhenCycled() {
        waitForText("one.txt")
        focusHome()
        pressHome(Key.DirectionRight)
        waitForText("Documents")
        openSettingsFromFilesRoot()

        // Row 3 is Hint bar: Full -> Compact -> Off.
        composeRule.onNodeWithTag("settings-list").requestFocus()
        composeRule.waitForIdle()
        pressSettings(Key.DirectionDown)
        pressSettings(Key.DirectionDown)
        pressSettings(Key.DirectionDown)
        pressSettings(Key.DirectionRight)
        waitForRow("Hint bar: Compact")

        pressSettings(Key.DirectionRight)
        waitForRow("Hint bar: Off")
        composeRule.onNodeWithTag("hint-bar").assertDoesNotExist()

        // Return to Home: hint bar stays hidden.
        back()
        waitForTag("actions-list")
        back()
        waitForText("Documents")
        composeRule.onNodeWithTag("hint-bar").assertDoesNotExist()

        // Re-open Settings and cycle Off -> Full: hint bar returns.
        openSettingsFromFilesRoot()
        composeRule.onNodeWithTag("settings-list").requestFocus()
        composeRule.waitForIdle()
        pressSettings(Key.DirectionDown)
        pressSettings(Key.DirectionDown)
        pressSettings(Key.DirectionDown)
        pressSettings(Key.DirectionRight)
        waitForRow("Hint bar: Full")
        waitForTag("hint-bar")
    }

    @Test
    fun storageInfoFromSettingsShowsRootUsageAndBackReturnsToSettings() {
        waitForText("one.txt")
        focusHome()
        pressHome(Key.DirectionRight)
        waitForText("Documents")
        openSettingsFromFilesRoot()

        // Row 5 is Storage info (0=Sort, 1=Order, 2=Hidden, 3=Hint bar, 4=Access, 5=Storage).
        composeRule.onNodeWithTag("settings-list").requestFocus()
        composeRule.waitForIdle()
        repeat(5) { pressSettings(Key.DirectionDown) }
        pressSettings(Key.DirectionCenter)

        waitForText("Storage")
        waitForText("Test storage")
        waitForText("Internal")

        back()
        waitForText("Settings")
    }

    private fun pressSettings(key: Key) {
        composeRule.onNodeWithTag("settings-list").performKeyInput { pressKey(key) }
        composeRule.waitForIdle()
    }

    private fun waitForRow(text: String) {
        composeRule.waitUntilExactlyOneExists(hasText(text, substring = true), timeoutMillis = 5_000)
    }

    private fun openDocuments() {
        focusHome()
        pressHome(Key.DirectionRight)
        waitForText("Documents")
        pressHome(Key.Two)
        pressHome(Key.DirectionCenter)
        waitForText("note.md")
    }

    private fun openSettingsFromFilesRoot() {
        focusHome()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Five) }
        waitForText("Settings")
        waitForRow("Sort: Name")
    }
}
