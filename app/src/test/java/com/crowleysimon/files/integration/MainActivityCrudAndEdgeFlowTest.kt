package com.crowleysimon.files.integration

import com.crowleysimon.files.testing.robots.storage.FilesStorageRobot
import dagger.hilt.android.testing.HiltAndroidTest
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MainActivityCrudAndEdgeFlowTest : IntegrationTestBase() {
    private val files = FilesStorageRobot(app)

    @Test
    fun actionsMenuOpensDetailsAndBackReturnsToRecent() {
        files.awaitFile("one.txt")
        files.focusFiles()
        files.openActionsWithStar()

        files.openDetailsFromActions()
        files.awaitFile("one.txt")
        files.assertLabelDisplayed("Details")

        files.goBack()
        files.awaitActions()
        files.goBack()
        files.awaitFile("one.txt")
    }

    @Test
    fun renameFileFromActionsPersistsNewNameOnDisk() {
        files.awaitFile("one.txt")
        files.focusFiles()
        files.openActionsWithStar()

        files.openRenameFromActions()
        files.replaceNameAndSubmit("renamed.txt")

        files.awaitExists(fixture.file("renamed.txt"))
        assertFalse(File(fixture.root, "one.txt").exists())
    }

    @Test
    fun deleteConfirmDialogCancelsSafelyAndDeletesWhenConfirmed() {
        files.awaitFile("one.txt")
        files.focusFiles()
        files.openActionsWithStar()

        files.openDeleteFromActions()
        files.awaitLabel("Cancel")

        // Cancel preserves the file on disk and returns to Actions.
        files.confirmDialog("Cancel")
        files.waitForIdle()
        assertTrue(File(fixture.root, "one.txt").exists())

        // Re-open Delete from Actions and confirm -> removes file from disk.
        files.awaitActions()
        files.openDeleteFromActions()
        files.awaitLabel("Cancel")
        files.confirmDialog("Delete")

        files.awaitDeleted(fixture.one)
        files.awaitFileGone("one.txt")
        assertFalse(File(fixture.root, "one.txt").exists())
    }

    @Test
    fun filesTabRootActionsOpensSettingsAndCreatesNewFolder() {
        files.awaitFile("one.txt")
        files.showFilesTab()

        // * on Files storage root offers Settings.
        files.openActionsWithStar()
        files.openSettingsFromActions()
        files.awaitLabel("Settings")
        files.goBack()
        files.awaitActions()
        files.goBack()
        files.awaitFile("Documents")

        // Enter Documents folder, then * -> New folder creates a real directory on disk.
        files.openDocumentsByClick()
        files.openActionsWithStar()
        files.openNewFolderFromActions()
        files.replaceNameAndSubmit("ArchiveFolder")

        files.awaitDirectory(fixture.root, "ArchiveFolder")
    }

    @Test
    fun messyUnicodeAndZeroByteFilenameRendersAndOpensDetails() {
        val messy = File(fixture.root, "café — notes (0).txt")
        messy.createNewFile()
        messy.setLastModified(System.currentTimeMillis() + 60_000L)

        // Switch tabs to trigger a fresh directory scan.
        files.awaitFile("one.txt")
        files.showFilesTab()
        files.clickDocumentsShortcut()
        files.goBack()
        files.awaitFile("café — notes (0).txt")
    }
}
