package com.crowleysimon.files.integration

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

        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")
        home.assertEntryAbsent(".secret.txt")

        // Navigate back to Files root and open Settings via * -> 5.
        app.back()
        home.awaitEntry("archive.zip")
        app.back()
        home.awaitEntry("Documents")
        app.settings.openFromFilesRoot()

        // Settings rows: 0=Sort, 1=Order, 2=Hidden files.
        app.settings.showHiddenFiles()

        // Return to Documents: .secret.txt should now be visible.
        app.back()
        app.actions.awaitOpen()
        app.back()
        home.awaitEntry("Documents")
        home.openFolderAt(position = 2, expectedEntry = ".secret.txt")

        // Recreate activity: real DataStore preserves showHidden = true.
        app.recreateActivity()
        home.awaitEntry(".secret.txt")

        // Toggle Hidden files back to Hidden and confirm dotfile disappears.
        app.back()
        home.awaitEntry("archive.zip")
        app.back()
        home.awaitEntry("Documents")
        app.settings.openFromFilesRoot()
        app.settings.hideHiddenFiles()

        app.back()
        app.actions.awaitOpen()
        app.back()
        home.awaitEntry("Documents")
        home.openFolderAt(position = 2, expectedEntry = "note.md")
        home.assertEntryAbsent(".secret.txt")
    }

    @Test
    fun sortOrderDescendingReversesFilesInFolder() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        val ascNoteTop = home.entryTop("note.md")
        val ascReportTop = home.entryTop("report.txt")
        assertTrue("Expected note.md above report.txt in ascending order", ascNoteTop < ascReportTop)

        app.back()
        home.awaitEntry("archive.zip")
        app.back()
        home.awaitEntry("Documents")
        app.settings.openFromFilesRoot()

        // Row 1 is Order: Ascending -> toggle to Descending with DirectionRight.
        app.settings.useDescendingOrder()

        app.back()
        app.actions.awaitOpen()
        app.back()
        home.awaitEntry("Documents")
        home.openFolderAt(position = 2, expectedEntry = "note.md")
        home.awaitEntry("report.txt")

        val descNoteTop = home.entryTop("note.md")
        val descReportTop = home.entryTop("report.txt")
        assertTrue("Expected report.txt above note.md in descending order", descReportTop < descNoteTop)
    }

    @Test
    fun hintBarStyleOffHidesHintBarAcrossScreensAndRestoresWhenCycled() {
        home.awaitEntry("one.txt")
        home.switchToFilesTab()
        home.awaitEntry("Documents")
        app.settings.openFromFilesRoot()

        // Row 3 is Hint bar: Full -> Compact -> Off.
        app.settings.cycleHintBarForward()
        app.settings.awaitHintBarCompact()
        app.settings.turnHintBarOff()
        app.assertHintBarAbsent()

        // Return to Home: hint bar stays hidden.
        app.back()
        app.actions.awaitOpen()
        app.back()
        home.awaitEntry("Documents")
        app.assertHintBarAbsent()

        // Re-open Settings and cycle Off -> Full: hint bar returns.
        app.settings.openFromFilesRoot()
        app.settings.cycleHintBarForward()
        app.settings.awaitHintBarFull()
        app.awaitHintBar()
    }

    @Test
    fun storageInfoFromSettingsShowsRootUsageAndBackReturnsToSettings() {
        home.awaitEntry("one.txt")
        home.switchToFilesTab()
        home.awaitEntry("Documents")
        app.settings.openFromFilesRoot()

        // Row 5 is Storage info (0=Sort, 1=Order, 2=Hidden, 3=Hint bar, 4=Access, 5=Storage).
        app.settings.openStorageInfo()
        app.settings.awaitStorageInfo("Test storage")

        app.back()
        app.settings.awaitOpen()
    }
}
