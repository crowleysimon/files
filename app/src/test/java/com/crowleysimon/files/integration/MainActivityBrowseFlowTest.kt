package com.crowleysimon.files.integration

import android.content.Intent
import android.view.KeyEvent
import com.crowleysimon.files.data.RecentOpenEntity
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
    @Test
    fun recentsLoadAndTabsSwitchWithArrowKeys() {
        home.awaitEntry("one.txt")

        home.switchToFilesTab()
        home.awaitEntry("Documents")
        home.assertEntryDisplayed("Test storage")

        home.switchToRecentTab()
        home.awaitEntry("one.txt")
    }

    @Test
    fun enteringAFolderAndOpeningAFileUsesTheRealProviderAndRoom() {
        registerViewHandler()
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        home.clickEntry("note.md")
        app.awaitActivityStarted()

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

        home.awaitRecentOpen(recentOpens, fixture.note.absolutePath)
    }

    @Test
    fun openingAFileWithNoHandlerShowsToastInsteadOfChooser() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        home.clickEntry("note.md")
        app.awaitFileOpenResult()

        assertNull(nextStartedIntent())
        assertEquals("No app can open this file", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun backWalksFromFolderToRootToRecent() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        app.back()
        home.awaitEntry("archive.zip")
        app.back()
        home.awaitEntry("Documents")
        app.back()
        home.awaitEntry("one.txt")
    }

    @Test
    fun searchFromThePoundKeyOpensAResultThroughTheRealActivityPath() {
        registerViewHandler()
        home.awaitEntry("one.txt")
        app.search.openWithPound()

        app.search.enterQuery("note")
        app.search.moveDownToResults()
        home.awaitEntry("note.md")
        app.search.focusResults()
        app.search.openFocusedResult()

        app.awaitActivityStarted()
        assertEquals(Intent.ACTION_CHOOSER, nextStartedIntent()?.action)

        app.back()
        home.awaitEntry("one.txt")
    }

    @Test
    fun callStarAndPoundWhileTheSearchFieldIsFocusedAreConsumedBeforeTheImeAndStayInert() {
        home.awaitEntry("one.txt")
        app.search.openWithPound()
        app.search.enterQuery("note")
        app.waitForIdle()

        app.search.assertSystemShortcutsConsumed(expectedQuery = "note")
    }

    @Test
    fun starWhileTheRenameFieldIsFocusedIsConsumedBeforeTheImeAndLeavesTheNameAlone() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")
        home.focusAt(2, "note.md")
        app.actions.openWithStarAwaitingTitle()
        app.actions.choose(3)
        app.editName.awaitField()
        app.editName.assertFocused()
        app.editName.assertName("note.md")

        app.editName.assertSystemShortcutsConsumed(expectedName = "note.md")
    }

    @Test
    fun keypadDigitsOnSearchAndRenameFieldsAreConsumedBeforeTheImeAndStayDigits() {
        home.awaitEntry("one.txt")
        app.search.openWithPound()
        app.search.enterQuery("note")
        app.waitForIdle()

        app.search.assertKeypadDigitsConsumed(
            digits = listOf(KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_3),
            expectedQuery = "note83",
        )

        app.search.moveDownToResults()
        app.back()
        home.awaitEntry("one.txt")

        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")
        home.focusAt(2, "note.md")
        app.actions.openWithStarAwaitingTitle()
        app.actions.choose(3)
        app.editName.awaitField()
        app.editName.assertFocused()

        app.editName.assertKeypadDigitsConsumed(
            digits = listOf(KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_3),
            expectedName = "83",
        )
    }

    @Test
    fun searchQueryIsDiscardedAfterLeavingTheScreen() {
        home.awaitEntry("one.txt")
        home.focus()
        app.search.openFromHint()

        app.search.enterQuery("note")
        app.search.moveDownToResults()
        home.awaitEntry("note.md")
        app.back()
        home.awaitEntry("one.txt")

        app.search.openFromHint()
        app.search.assertQuery("")
    }

    @Test
    fun starOpensActionsAndTheNumberedDetailsRoute() {
        home.awaitEntry("one.txt")
        home.focus()
        app.actions.openWithStarAwaitingTitle()

        app.actions.choose(8)
        app.actions.awaitDetails()
        home.assertEntryDisplayed("one.txt")

        app.back()
        app.actions.awaitTitle()
        app.back()
        home.awaitEntry("one.txt")
    }

    @Test
    fun newFolderAndRenameWriteRealFiles() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        home.focus()
        app.actions.openWithStarAwaitingTitle()
        app.actions.choose(7)
        app.editName.awaitNewFolderDialog()
        app.editName.typeName("Archive")
        app.editName.submit()
        home.awaitEntry("note.md")
        assertTrue(fixture.file("Documents/sub/Archive").isDirectory)

        home.focusAt(2, "note.md")
        app.actions.openWithStarAwaitingTitle()
        app.actions.choose(3)
        app.editName.awaitField()
        app.editName.replaceName("renamed.md")
        app.editName.submit()
        home.awaitEntry("renamed.md")
        assertFalse(fixture.note.exists())
        assertTrue(fixture.file("Documents/renamed.md").isFile)
    }

    @Test
    fun deleteCancelKeepsAndConfirmDeletesTheFileAndItsOpenHistory() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")
        runBlocking { recentOpens.upsert(RecentOpenEntity(fixture.note.absolutePath, 123L)) }

        home.focusAt(2, "note.md")
        app.actions.openWithStarAwaitingTitle()
        app.actions.choose(7)
        app.actions.awaitDeleteDialog()

        app.back()
        app.actions.awaitTitle()
        assertTrue(fixture.note.isFile)

        app.back()
        home.awaitEntry("note.md")
        home.assertEntrySelected("note.md")
        app.actions.openWithStarAwaitingTitle()
        app.actions.choose(7)
        app.actions.awaitDeleteDialog()
        app.actions.confirmBatchAction()

        app.destination.awaitChanged(1)
        home.clickOkHint()
        home.awaitEntry("report.txt")
        assertFalse(fixture.note.exists())
        home.awaitRecentOpenRemoved(recentOpens, fixture.note.absolutePath)
    }
}
