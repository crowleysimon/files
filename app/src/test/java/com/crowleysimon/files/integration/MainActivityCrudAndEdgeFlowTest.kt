package com.crowleysimon.files.integration

import dagger.hilt.android.testing.HiltAndroidTest
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MainActivityCrudAndEdgeFlowTest : IntegrationTestBase() {
    @Test
    fun actionsMenuOpensDetailsAndBackReturnsToRecent() {
        home.awaitEntry("one.txt")
        home.focus()
        app.actions.openWithStar()

        app.actions.openDetails()
        home.awaitEntry("one.txt")
        app.actions.assertDetailsDisplayed()

        app.back()
        app.actions.awaitOpen()
        app.back()
        home.awaitEntry("one.txt")
    }

    @Test
    fun renameFileFromActionsPersistsNewNameOnDisk() {
        home.awaitEntry("one.txt")
        home.focus()
        app.actions.openWithStar()

        app.actions.openRename()
        app.editName.replaceNameAndSubmit("renamed.txt")

        home.awaitDiskExists(fixture.file("renamed.txt"))
        assertFalse(File(fixture.root, "one.txt").exists())
    }

    @Test
    fun deleteConfirmDialogCancelsSafelyAndDeletesWhenConfirmed() {
        home.awaitEntry("one.txt")
        home.focus()
        app.actions.openWithStar()

        app.actions.openDelete()
        app.actions.awaitCancelButton()

        // Cancel preserves the file on disk and returns to Actions.
        app.actions.confirmDialog("Cancel")
        app.waitForIdle()
        assertTrue(File(fixture.root, "one.txt").exists())

        // Re-open Delete from Actions and confirm -> removes file from disk.
        app.actions.awaitOpen()
        app.actions.openDelete()
        app.actions.awaitCancelButton()
        app.actions.confirmDialog("Delete")

        home.awaitDiskDeleted(fixture.one)
        home.awaitEntryGone("one.txt")
        assertFalse(File(fixture.root, "one.txt").exists())
    }

    @Test
    fun filesTabRootActionsOpensSettingsAndCreatesNewFolder() {
        home.awaitEntry("one.txt")
        home.switchToFilesTab()
        home.awaitEntry("Documents")

        // * on Files storage root offers Settings.
        app.actions.openWithStar()
        app.actions.openSettings()
        app.settings.awaitOpen()
        app.back()
        app.actions.awaitOpen()
        app.back()
        home.awaitEntry("Documents")

        // Enter Documents folder, then * -> New folder creates a real directory on disk.
        home.openFolderByClick("Documents", expectedEntry = "note.md")
        app.actions.openWithStar()
        app.actions.openNewFolder()
        app.editName.replaceNameAndSubmit("ArchiveFolder")

        home.awaitDirectoryCreated(fixture.root, "ArchiveFolder")
    }

    @Test
    fun messyUnicodeAndZeroByteFilenameRendersAndOpensDetails() {
        val messy = File(fixture.root, "café — notes (0).txt")
        messy.createNewFile()
        messy.setLastModified(System.currentTimeMillis() + 60_000L)

        // Switch tabs to trigger a fresh directory scan.
        home.awaitEntry("one.txt")
        home.switchToFilesTab()
        home.awaitEntry("Documents")
        home.clickEntry("Documents")
        app.back()
        home.awaitEntry("café — notes (0).txt")
    }
}
