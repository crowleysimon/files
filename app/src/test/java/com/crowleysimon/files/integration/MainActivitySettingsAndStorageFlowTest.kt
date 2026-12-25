package com.crowleysimon.files.integration

import com.crowleysimon.files.testing.robots.storage.FilesStorageRobot
import com.crowleysimon.files.testing.robots.storage.SettingsRobot
import dagger.hilt.android.testing.HiltAndroidTest
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MainActivitySettingsAndStorageFlowTest : IntegrationTestBase() {
    private val files = FilesStorageRobot(app)
    private val settings = SettingsRobot(app, files)

    @Test
    fun showHiddenToggleRevealsDotfilePersistsAcrossRecreationAndHidesAgain() {
        val hidden = File(fixture.documents, ".secret.txt").apply { writeText("top secret") }
        assertTrue(hidden.isFile)

        files.awaitFile("one.txt")
        files.openDocumentsFromRecent()
        files.assertFileAbsent(".secret.txt")

        // Navigate back to Files root and open Settings via * -> 5.
        files.goBack()
        files.awaitFile("archive.zip")
        files.goBack()
        files.awaitFile("Documents")
        settings.openFromFilesRoot()

        // Settings rows: 0=Sort, 1=Order, 2=Hidden files.
        settings.showHiddenFiles()

        // Return to Documents: .secret.txt should now be visible.
        files.goBack()
        files.awaitActions()
        files.goBack()
        files.awaitFile("Documents")
        files.enterDocumentsFromFilesRoot()
        files.awaitFile(".secret.txt")

        // Recreate activity: real DataStore preserves showHidden = true.
        files.recreateActivity()
        files.awaitFile(".secret.txt")

        // Toggle Hidden files back to Hidden and confirm dotfile disappears.
        files.goBack()
        files.awaitFile("archive.zip")
        files.goBack()
        files.awaitFile("Documents")
        settings.openFromFilesRoot()
        settings.hideHiddenFiles()

        files.goBack()
        files.awaitActions()
        files.goBack()
        files.awaitFile("Documents")
        files.enterDocumentsFromFilesRoot()
        files.awaitFile("note.md")
        files.assertFileAbsent(".secret.txt")
    }

    @Test
    fun sortOrderDescendingReversesFilesInFolder() {
        files.awaitFile("one.txt")
        files.openDocumentsFromRecent()

        val ascNoteTop = files.fileTop("note.md")
        val ascReportTop = files.fileTop("report.txt")
        assertTrue("Expected note.md above report.txt in ascending order", ascNoteTop < ascReportTop)

        files.goBack()
        files.awaitFile("archive.zip")
        files.goBack()
        files.awaitFile("Documents")
        settings.openFromFilesRoot()

        // Row 1 is Order: Ascending -> toggle to Descending with DirectionRight.
        settings.useDescendingOrder()

        files.goBack()
        files.awaitActions()
        files.goBack()
        files.awaitFile("Documents")
        files.enterDocumentsFromFilesRoot()
        files.awaitFile("note.md")
        files.awaitFile("report.txt")

        val descNoteTop = files.fileTop("note.md")
        val descReportTop = files.fileTop("report.txt")
        assertTrue("Expected report.txt above note.md in descending order", descReportTop < descNoteTop)
    }

    @Test
    fun hintBarStyleOffHidesHintBarAcrossScreensAndRestoresWhenCycled() {
        files.awaitFile("one.txt")
        files.showFilesTab()
        settings.openFromFilesRoot()

        // Row 3 is Hint bar: Full -> Compact -> Off.
        settings.cycleHintBarForward()
        settings.awaitHintBarCompact()
        settings.turnHintBarOff()
        settings.assertHintBarAbsent()

        // Return to Home: hint bar stays hidden.
        files.goBack()
        files.awaitActions()
        files.goBack()
        files.awaitFile("Documents")
        settings.assertHintBarAbsent()

        // Re-open Settings and cycle Off -> Full: hint bar returns.
        settings.openFromFilesRoot()
        settings.cycleHintBarForward()
        settings.awaitHintBarFull()
        settings.awaitHintBar()
    }

    @Test
    fun storageInfoFromSettingsShowsRootUsageAndBackReturnsToSettings() {
        files.awaitFile("one.txt")
        files.showFilesTab()
        settings.openFromFilesRoot()

        // Row 5 is Storage info (0=Sort, 1=Order, 2=Hidden, 3=Hint bar, 4=Access, 5=Storage).
        settings.openStorageInfo()
        settings.awaitStorageInfo()

        files.goBack()
        settings.awaitSettings()
    }
}
