package com.crowleysimon.files.integration

import com.crowleysimon.files.testing.robots.storage.DestinationRobot
import com.crowleysimon.files.testing.robots.storage.FilesStorageRobot
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MainActivityCopyMoveFlowTest : IntegrationTestBase() {
    private val files = FilesStorageRobot(app)
    private val destination = DestinationRobot(app)

    @Test
    fun copyFileToAnotherFolderPreservesSourceAndWritesCopy() {
        files.awaitFile("one.txt")
        files.openDocumentsFromRecent()

        // Focus note.md (item 2 in Documents: 1=sub, 2=note.md, 3=report.txt) and open Actions -> Copy (5).
        files.focusFile(2, "note.md")
        files.openActionsWithStar()
        files.chooseActionsItem(5)

        // DestinationScreen starts in Documents. Go up to root, then enter Download.
        destination.awaitDestination("Copy to", "sub")
        destination.goUp()
        destination.awaitFolder("Download")

        destination.focusDestinations()
        // Rows in root: 0=Copy here, 1=New folder, 2=Documents, 3=Download.
        destination.moveDown(3)
        destination.openFocusedRow()
        destination.awaitEmptyFolder()

        // Confirm Copy here with hardware Call key.
        destination.focusDestinations()
        destination.confirmCopyHereWithCall()

        destination.awaitChanged(1)
        destination.completeOperation()

        files.awaitFile("note.md")
        assertTrue(fixture.note.isFile)
        val copied = fixture.file("Download/note.md")
        assertTrue(copied.isFile)
        assertEquals("# note", copied.readText())
    }

    @Test
    fun moveFileIntoNewFolderCreatedFromDestination() {
        files.awaitFile("one.txt")
        files.openDocumentsFromRecent()

        // Focus report.txt (item 3 in Documents) and open Actions -> Move (6).
        files.focusFile(3, "report.txt")
        files.openActionsWithStar()
        files.chooseActionsItem(6)

        destination.awaitDestination("Move to", "sub")

        // Create a new folder directly from DestinationScreen via * key.
        destination.requestNewFolder()
        destination.createNamedFolder("MovedHere")

        // Returns to DestinationScreen with MovedHere listed (sorted before sub).
        destination.awaitDestination("Move to", "MovedHere")
        destination.focusDestinations()
        // Rows: 0=Move here, 1=New folder, 2=MovedHere, 3=sub.
        destination.moveDown(2)
        destination.openFocusedRow()
        destination.awaitEmptyFolder()

        // Row 0 is Move here; confirm via DirectionCenter.
        destination.focusDestinations()
        destination.openFocusedRow()

        destination.awaitChanged(1)
        destination.completeOperation()

        files.awaitFile("MovedHere")
        assertFalse(fixture.report.exists())
        val moved = fixture.file("Documents/MovedHere/report.txt")
        assertTrue(moved.isFile)
        assertEquals("report", moved.readText())
    }

    @Test
    fun copyFolderIntoItselfIsRefusedAndBlocksCall() {
        files.awaitFile("one.txt")
        files.openDocumentsFromRecent()

        // Focus sub (item 1 in Documents, a directory) and open Actions -> Copy (4 for directories).
        files.focusFiles()
        files.assertFileSelected("sub")
        files.openActionsWithStar()
        files.chooseActionsItem(4)

        destination.awaitDestination("Copy to", "sub")

        // Enter sub: copying sub into sub is refused.
        destination.focusDestinations()
        // Rows: 0=Copy here, 1=New folder, 2=sub.
        destination.moveDown(2)
        destination.openFocusedRow()

        files.awaitLabel("A folder cannot be copied into itself")
        destination.assertCompletionUnavailable()

        // Pressing Call while refused must not start an operation.
        destination.attemptRefusedCall()
        destination.assertRefusalDisplayed()

        // Back goes up to Documents where Copy here is allowed again, then up to root, then exits.
        destination.goUp()
        destination.awaitCallHint()
        destination.goUp()
        destination.awaitFolder("Download")
        destination.goUp()
        files.awaitActions()
        files.goBack()
        files.awaitFile("note.md")
    }
}
