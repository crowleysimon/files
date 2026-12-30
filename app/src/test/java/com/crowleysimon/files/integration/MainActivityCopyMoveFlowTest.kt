package com.crowleysimon.files.integration

import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@HiltAndroidTest
class MainActivityCopyMoveFlowTest : IntegrationTestBase() {
    @Test
    fun copyFileToAnotherFolderPreservesSourceAndWritesCopy() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        // Focus note.md (item 2 in Documents: 1=sub, 2=note.md, 3=report.txt) and open Actions -> Copy (5).
        home.focusAt(2, "note.md")
        app.actions.openWithStar()
        app.actions.choose(5)

        // DestinationScreen starts in Documents. Go up to root, then enter Download.
        app.destination.awaitDestination("Copy to", "sub")
        app.destination.goUp()
        app.destination.awaitFolder("Download")

        app.destination.focus()
        // Rows in root: 0=Copy here, 1=New folder, 2=Documents, 3=Download.
        app.destination.moveDown(3)
        app.destination.openFocusedRow()
        app.destination.awaitEmptyFolder()

        // Confirm Copy here with hardware Call key.
        app.destination.focus()
        app.destination.confirmCopyHereWithCall()

        app.destination.awaitChanged(1)
        app.destination.completeOperation()

        home.awaitEntry("note.md")
        assertTrue(fixture.note.isFile)
        val copied = fixture.file("Download/note.md")
        assertTrue(copied.isFile)
        assertEquals("# note", copied.readText())
    }

    @Test
    fun moveFileIntoNewFolderCreatedFromDestination() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        // Focus report.txt (item 3 in Documents) and open Actions -> Move (6).
        home.focusAt(3, "report.txt")
        app.actions.openWithStar()
        app.actions.choose(6)

        app.destination.awaitDestination("Move to", "sub")

        // Create a new folder directly from DestinationScreen via * key.
        app.destination.requestNewFolder()
        app.destination.createNamedFolder("MovedHere")

        // Returns to DestinationScreen with MovedHere listed (sorted before sub).
        app.destination.awaitDestination("Move to", "MovedHere")
        app.destination.focus()
        // Rows: 0=Move here, 1=New folder, 2=MovedHere, 3=sub.
        app.destination.moveDown(2)
        app.destination.openFocusedRow()
        app.destination.awaitEmptyFolder()

        // Row 0 is Move here; confirm via DirectionCenter.
        app.destination.focus()
        app.destination.openFocusedRow()

        app.destination.awaitChanged(1)
        app.destination.completeOperation()

        home.awaitEntry("MovedHere")
        assertFalse(fixture.report.exists())
        val moved = fixture.file("Documents/MovedHere/report.txt")
        assertTrue(moved.isFile)
        assertEquals("report", moved.readText())
    }

    @Test
    fun copyFolderIntoItselfIsRefusedAndBlocksCall() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        // Focus sub (item 1 in Documents, a directory) and open Actions -> Copy (4 for directories).
        home.focus()
        home.assertEntrySelected("sub")
        app.actions.openWithStar()
        app.actions.choose(4)

        app.destination.awaitDestination("Copy to", "sub")

        // Enter sub: copying sub into sub is refused.
        app.destination.focus()
        // Rows: 0=Copy here, 1=New folder, 2=sub.
        app.destination.moveDown(2)
        app.destination.openFocusedRow()

        app.destination.awaitRefusal()
        app.destination.assertCompletionUnavailable()

        // Pressing Call while refused must not start an operation.
        app.destination.attemptRefusedCall()
        app.destination.assertRefusalDisplayed()

        // Back goes up to Documents where Copy here is allowed again, then up to root, then exits.
        app.destination.goUp()
        app.destination.awaitCallHint()
        app.destination.goUp()
        app.destination.awaitFolder("Download")
        app.destination.goUp()
        app.actions.awaitOpen()
        app.back()
        home.awaitEntry("note.md")
    }
}
