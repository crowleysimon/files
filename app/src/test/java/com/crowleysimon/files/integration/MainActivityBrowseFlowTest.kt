package com.crowleysimon.files.integration

import android.content.Intent
import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.data.RecentOpenEntity
import com.crowleysimon.files.testing.robots.flows.FilesActionsFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesBrowseFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesEditNameFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesSearchFlowRobot
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.shadows.ShadowToast

@HiltAndroidTest
class MainActivityBrowseFlowTest : IntegrationTestBase() {
    private val browse = FilesBrowseFlowRobot(app, home)
    private val search = FilesSearchFlowRobot(app, home)
    private val actions = FilesActionsFlowRobot(app)
    private val editName = FilesEditNameFlowRobot(app)

    @Test
    fun recentsLoadAndTabsSwitchWithArrowKeys() {
        home.awaitFile("one.txt")

        home.focusFiles()
        home.pressGridKey(Key.DirectionRight)
        home.awaitFile("Documents")
        home.assertFileDisplayed("Test storage")

        home.pressGridKey(Key.DirectionLeft)
        home.awaitFile("one.txt")
    }

    @Test
    fun enteringAFolderAndOpeningAFileUsesTheRealProviderAndRoom() {
        registerViewHandler()
        home.awaitFile("one.txt")
        browse.openDocuments()

        browse.openNote()
        browse.awaitActivityStarted()

        val chooser = nextStartedIntent()
        assertNotNull(chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser!!.action)
        val inner = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(inner)
        assertEquals("content", inner!!.data?.scheme)
        assertEquals(
            "${activity.packageName}.fileprovider",
            inner.data?.authority,
        )

        browse.awaitRecentOpen(recentOpens, fixture.note.absolutePath)
    }

    @Test
    fun openingAFileWithNoHandlerShowsToastInsteadOfChooser() {
        home.awaitFile("one.txt")
        browse.openDocuments()

        browse.openNote()
        browse.awaitFileOpenResult()

        assertNull(nextStartedIntent())
        assertEquals("No app can open this file", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun backWalksFromFolderToRootToRecent() {
        home.awaitFile("one.txt")
        browse.openDocuments()

        back()
        home.awaitFile("archive.zip")
        back()
        home.awaitFile("Documents")
        back()
        home.awaitFile("one.txt")
    }

    @Test
    fun searchFromThePoundKeyOpensAResultThroughTheRealActivityPath() {
        registerViewHandler()
        home.awaitFile("one.txt")
        search.openWithPoundKeyAfterFocusingHome()

        search.enterQuery("note")
        search.moveDownToResults()
        home.awaitFile("note.md")
        search.focusResults()
        search.openFocusedResult()

        browse.awaitActivityStarted()
        assertEquals(Intent.ACTION_CHOOSER, nextStartedIntent()?.action)

        back()
        home.awaitFile("one.txt")
    }

    @Test
    fun callStarAndPoundWhileTheSearchFieldIsFocusedAreConsumedBeforeTheImeAndStayInert() {
        home.awaitFile("one.txt")
        search.openWithPoundKeyAfterFocusingHome()
        search.enterQuery("note")
        search.waitForIdle()

        search.assertSystemShortcutsAreConsumedAndLeaveQueryAlone()
    }

    @Test
    fun starWhileTheRenameFieldIsFocusedIsConsumedBeforeTheImeAndLeavesTheNameAlone() {
        home.awaitFile("one.txt")
        browse.openDocuments()
        browse.selectNoteForAction()
        actions.openWithStar()
        actions.focusList()
        actions.chooseRename()
        editName.awaitField()
        editName.assertFocused()
        editName.assertName("note.md")

        editName.assertSystemShortcutsAreConsumedAndLeaveNameAlone()
    }

    @Test
    fun keypadDigitsOnSearchAndRenameFieldsAreConsumedBeforeTheImeAndStayDigits() {
        home.awaitFile("one.txt")
        search.openWithPoundKeyAfterFocusingHome()
        search.enterQuery("note")
        search.waitForIdle()

        search.assertKeypadDigitsAreConsumedAndStayDigits()

        search.moveDownToResults()
        back()
        home.awaitFile("one.txt")

        browse.openDocuments()
        browse.selectNoteForAction()
        actions.openWithStar()
        actions.focusList()
        actions.chooseRename()
        editName.awaitField()
        editName.assertFocused()

        editName.assertKeypadDigitsAreConsumedAndStayDigits()
    }

    @Test
    fun searchQueryIsDiscardedAfterLeavingTheScreen() {
        home.awaitFile("one.txt")
        home.focusFiles()
        search.openFromHint()

        search.enterQuery("note")
        search.moveDownToResults()
        home.awaitFile("note.md")
        back()
        home.awaitFile("one.txt")

        search.openFromHint()
        search.assertQuery("")
    }

    @Test
    fun starOpensActionsAndTheNumberedDetailsRoute() {
        home.awaitFile("one.txt")
        home.focusFiles()
        actions.openWithStar()

        actions.focusList()
        actions.waitForIdle()
        actions.chooseDetails()
        waitForText("Details")
        home.assertFileDisplayed("one.txt")

        back()
        waitForText("Actions")
        back()
        home.awaitFile("one.txt")
    }

    @Test
    fun newFolderAndRenameWriteRealFiles() {
        home.awaitFile("one.txt")
        browse.openDocuments()

        home.focusFiles()
        actions.openWithStar()
        actions.focusList()
        actions.chooseNewFolder()
        waitForText("New folder")
        editName.typeName("Archive")
        editName.submit()
        home.awaitFile("note.md")
        assertTrue(fixture.file("Documents/sub/Archive").isDirectory)

        browse.selectNoteForAction()
        actions.openWithStar()
        actions.focusList()
        actions.chooseRename()
        editName.awaitField()
        editName.replaceName("renamed.md")
        editName.submit()
        home.awaitFile("renamed.md")
        assertFalse(fixture.note.exists())
        assertTrue(fixture.file("Documents/renamed.md").isFile)
    }

    @Test
    fun deleteCancelKeepsAndConfirmDeletesTheFileAndItsOpenHistory() {
        home.awaitFile("one.txt")
        browse.openDocuments()
        runBlocking { recentOpens.upsert(RecentOpenEntity(fixture.note.absolutePath, 123L)) }

        browse.selectNoteForAction()
        actions.openWithStar()
        actions.focusList()
        actions.chooseDelete()
        waitForText("Delete")

        back()
        waitForText("Actions")
        assertTrue(fixture.note.isFile)

        back()
        home.awaitFile("note.md")
        browse.selectNoteForAction()
        actions.openWithStar()
        actions.focusList()
        actions.chooseDelete()
        waitForText("Delete")
        actions.confirmAction()

        waitForText("Changed 1 item")
        home.clickHint("OK")
        home.awaitFile("report.txt")
        assertFalse(fixture.note.exists())
        browse.awaitRecentOpenRemoved(recentOpens, fixture.note.absolutePath)
    }
}
