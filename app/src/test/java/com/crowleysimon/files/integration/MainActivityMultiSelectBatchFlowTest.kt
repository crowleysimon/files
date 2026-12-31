package com.crowleysimon.files.integration

import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MainActivityMultiSelectBatchFlowTest : IntegrationTestBase() {
    @Test
    fun selectMultipleFilesAndBatchDeleteRemovesAllSelectedAndClearsMode() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        // Focus note.md (item 2) -> * -> Select (4 for a file).
        home.focusAt(2, "note.md")
        app.actions.openWithStar()
        app.actions.choose(4)
        home.awaitSelectionCount(1)

        // Move down to report.txt and toggle it with Center.
        home.focus()
        home.moveFocusDown()
        home.toggleFocusedSelection()
        home.awaitSelectionCount(2)

        // Hardware Call in selection mode opens selection Actions; Delete is item 3.
        app.actions.openForSelectionWithCall()
        app.actions.choose(3)

        app.actions.awaitBatchDeleteConfirmation(2)
        app.actions.confirmBatchAction()

        app.destination.awaitChanged(2)
        app.destination.completeOperation()

        home.awaitEntry("sub")
        home.awaitSelectionCountGone(2)
        assertFalse(fixture.note.exists())
        assertFalse(fixture.report.exists())
        assertTrue(fixture.sub.isDirectory)
    }

    @Test
    fun selectAllAndBatchCopyCopiesAllVisibleItemsToDestination() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        // Enter selection mode on note.md.
        home.focusAt(2, "note.md")
        app.actions.openWithStar()
        app.actions.choose(4)
        home.awaitSelectionCount(1)

        // Open selection Actions (1 selected -> 1=Copy, 2=Move, 3=Delete, 4=Details, 5=Select all).
        app.actions.openWithStar()
        app.actions.choose(5)
        home.awaitSelectionCount(3)

        // Open selection Actions via Call -> Copy (1).
        app.actions.openForSelectionWithCall()
        app.actions.choose(1)

        // Navigate up to root and into Download.
        app.destination.awaitDestination("Copy to", "sub")
        app.destination.goUp()
        app.destination.awaitFolder("Download")
        app.destination.focus()
        app.destination.moveDown(3)
        app.destination.openFocusedRow()
        app.destination.awaitEmptyFolder()

        app.destination.focus()
        app.destination.openFocusedRow()

        try {
            app.destination.awaitChanged(3)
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
        app.destination.completeOperation()

        home.awaitEntry("note.md")
        home.awaitSelectionCountGone(3)
        assertTrue(fixture.file("Download/note.md").isFile)
        assertTrue(fixture.file("Download/report.txt").isFile)
        assertTrue(fixture.file("Download/sub").isDirectory)
        assertTrue(fixture.note.isFile)
        assertTrue(fixture.report.isFile)
        assertTrue(fixture.sub.isDirectory)
    }

    @Test
    fun backClearsSelectionBeforeNavigatingUpAndClearSelectionActionWorks() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        // Enter selection mode on note.md.
        home.focusAt(2, "note.md")
        app.actions.openWithStar()
        app.actions.choose(4)
        home.awaitSelectionCount(1)

        // First Back exits selection mode without leaving Documents.
        app.back()
        home.awaitSelectionCountGone(1)
        home.awaitEntry("note.md")

        // Re-enter selection mode and clear via selection Actions -> Clear selection (6 for 1 item).
        home.assertEntrySelected("note.md")
        app.actions.openWithStar()
        app.actions.choose(4)
        home.awaitSelectionCount(1)

        app.actions.openWithStar()
        app.actions.choose(6)
        home.awaitSelectionCountGone(1)
        home.awaitEntry("note.md")

        // Now Back navigates up to root.
        app.back()
        home.awaitEntry("archive.zip")
    }
}
