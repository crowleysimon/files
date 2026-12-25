package com.crowleysimon.files.integration

import com.crowleysimon.files.testing.robots.storage.DestinationRobot
import com.crowleysimon.files.testing.robots.storage.FilesStorageRobot
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MainActivityMultiSelectBatchFlowTest : IntegrationTestBase() {
    private val files = FilesStorageRobot(app)
    private val destination = DestinationRobot(app)

    @Test
    fun selectMultipleFilesAndBatchDeleteRemovesAllSelectedAndClearsMode() {
        files.awaitFile("one.txt")
        files.openDocumentsFromRecent()

        // Focus note.md (item 2) -> * -> Select (4 for a file).
        files.focusFile(2, "note.md")
        files.openActionsWithStar()
        files.chooseActionsItem(4)
        files.awaitSelectionCount(1)

        // Move down to report.txt and toggle it with Center.
        files.focusFiles()
        files.moveHomeFocusDown()
        files.toggleFocusedSelection()
        files.awaitSelectionCount(2)

        // Hardware Call in selection mode opens selection Actions; Delete is item 3.
        files.openSelectionActionsWithCall()
        files.chooseActionsItem(3)

        files.awaitBatchDeleteConfirmation(2)
        files.confirmBatchAction()

        destination.awaitChanged(2)
        destination.completeOperation()

        files.awaitFile("sub")
        files.awaitSelectionCountGone(2)
        assertFalse(fixture.note.exists())
        assertFalse(fixture.report.exists())
        assertTrue(fixture.sub.isDirectory)
    }

    @Test
    fun selectAllAndBatchCopyCopiesAllVisibleItemsToDestination() {
        files.awaitFile("one.txt")
        files.openDocumentsFromRecent()

        // Enter selection mode on note.md.
        files.focusFile(2, "note.md")
        files.openActionsWithStar()
        files.chooseActionsItem(4)
        files.awaitSelectionCount(1)

        // Open selection Actions (1 selected -> 1=Copy, 2=Move, 3=Delete, 4=Details, 5=Select all).
        files.openActionsWithStar()
        files.chooseActionsItem(5)
        files.awaitSelectionCount(3)

        // Open selection Actions via Call -> Copy (1).
        files.openSelectionActionsWithCall()
        files.chooseActionsItem(1)

        // Navigate up to root and into Download.
        destination.awaitDestination("Copy to", "sub")
        destination.goUp()
        destination.awaitFolder("Download")
        destination.focusDestinations()
        destination.moveDown(3)
        destination.openFocusedRow()
        destination.awaitEmptyFolder()

        destination.focusDestinations()
        destination.openFocusedRow()

        try {
            destination.awaitChanged(3)
        } catch (failure: Throwable) {
            // Robolectric may suppress Compose logging and stderr; retain the saved journal.
            var journal = ""
            listOf("file_operations", "file_operation_entries", "selection_payloads").forEach { table ->
                journal += "$table:\n"
                database.openHelper.readableDatabase.query("SELECT * FROM $table", emptyArray()).use {
                    while (it.moveToNext()) {
                        journal += (0 until it.columnCount).joinToString("|") { index -> it.getString(index).orEmpty() } + "\n"
                    }
                }
            }
            throw AssertionError("Saved journal:\n$journal", failure)
        }
        destination.completeOperation()

        files.awaitFile("note.md")
        files.awaitSelectionCountGone(3)
        assertTrue(fixture.file("Download/note.md").isFile)
        assertTrue(fixture.file("Download/report.txt").isFile)
        assertTrue(fixture.file("Download/sub").isDirectory)
        assertTrue(fixture.note.isFile)
        assertTrue(fixture.report.isFile)
        assertTrue(fixture.sub.isDirectory)
    }

    @Test
    fun backClearsSelectionBeforeNavigatingUpAndClearSelectionActionWorks() {
        files.awaitFile("one.txt")
        files.openDocumentsFromRecent()

        // Enter selection mode on note.md.
        files.focusFile(2, "note.md")
        files.openActionsWithStar()
        files.chooseActionsItem(4)
        files.awaitSelectionCount(1)

        // First Back exits selection mode without leaving Documents.
        files.goBack()
        files.awaitSelectionCountGone(1)
        files.awaitFile("note.md")

        // Re-enter selection mode and clear via selection Actions -> Clear selection (6 for 1 item).
        files.focusFile(2, "note.md")
        files.openActionsWithStar()
        files.chooseActionsItem(4)
        files.awaitSelectionCount(1)

        files.openActionsWithStar()
        files.chooseActionsItem(6)
        files.awaitSelectionCountGone(1)
        files.awaitFile("note.md")

        // Now Back navigates up to root.
        files.goBack()
        files.awaitFile("archive.zip")
    }
}
