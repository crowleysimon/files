package com.crowleysimon.files.integration

import android.content.Intent
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf

@HiltAndroidTest
class MainActivityHintFlowTest : IntegrationTestBase() {
    @Test
    fun searchAndResultsHintsWalkTheSameRoutesAsTheKeypad() {
        home.awaitEntry("one.txt")

        home.switchToFilesTab()
        home.awaitEntry("Documents")
        app.search.openFromHint()

        app.search.enterQuery("note")
        app.search.clickResultsHint()
        home.awaitEntry("note.md")
        app.back()
        home.awaitEntry("Documents")
        app.back()
        home.awaitEntry("one.txt")
    }

    @Test
    fun searchStarHintOpensActionsForTheSelectedResultInNormalMode() {
        home.awaitEntry("one.txt")
        app.search.openFromHint()

        app.search.enterQuery("note")
        app.search.clickResultsHint()
        home.awaitEntry("note.md")
        app.search.assertNormalModeActionsAvailable()

        app.search.openActionsForSelectedResultWithHint()
        app.actions.assertOptionsInclude("Rename", "Details")
    }

    @Test
    fun backFromSearchActionsRestoresFocusToTheResultRow() {
        home.awaitEntry("one.txt")
        app.search.openFromHint()

        app.search.enterQuery("note")
        app.search.clickResultsHint()
        home.awaitEntry("note.md")
        app.search.openActionsForSelectedResultWithHint()

        app.back()
        home.awaitEntry("note.md")
        app.search.assertResultFocusRestored(selectedEntry = "note.md")
    }

    @Test
    fun searchBackHintErasesBeforeItCloses() {
        home.awaitEntry("one.txt")
        app.search.openFromHint()

        app.search.enterQuery("note")
        app.search.clickBackHint()
        app.search.assertQueryContains("not")
        app.search.clickBackHint()
        app.search.assertQueryContains("no")
    }

    @Test
    fun editNameDownHintFocusesSaveAndOkSaves() {
        home.awaitEntry("one.txt")
        home.switchToFilesTab()
        home.awaitEntry("Documents")
        home.openFolderByClick("Documents", expectedEntry = "note.md")
        home.focus()
        app.actions.openWithStarAwaitingTitle()
        app.actions.choose(7)
        app.editName.awaitField()

        app.editName.typeName("HintFolder")
        app.editName.clickDownHint()
        app.editName.assertSaveFocused()
        app.editName.clickOkHint()
        home.awaitEntry("note.md")
        assertTrue(fixture.file("Documents/sub/HintFolder").isDirectory)
    }

    @Test
    fun callHintOpensTheSelectedFile() {
        registerViewHandler()
        home.awaitEntry("one.txt")
        home.clickCallHint()
        app.awaitActivityStarted()
        val chooser = shadowOf(activity).nextStartedActivity
        assertNotNull(chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser!!.action)
    }
}
