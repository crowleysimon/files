package com.crowleysimon.files.integration

import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.testing.robots.flows.FilesActionsFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesEditNameFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesHardwareFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesSearchFlowRobot
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf

@HiltAndroidTest
class MainActivityHintFlowTest : IntegrationTestBase() {
    private val search = FilesSearchFlowRobot(app, home)
    private val actions = FilesActionsFlowRobot(app)
    private val editName = FilesEditNameFlowRobot(app)
    private val hardware = FilesHardwareFlowRobot(app)

    @Test
    fun searchAndResultsHintsWalkTheSameRoutesAsTheKeypad() {
        home.awaitFile("one.txt")

        home.focusFiles()
        home.pressGridKey(Key.DirectionRight)
        home.awaitFile("Documents")
        search.openFromHint()

        search.enterQuery("note")
        search.clickResultsHint()
        home.awaitFile("note.md")
        back()
        home.awaitFile("Documents")
        back()
        home.awaitFile("one.txt")
    }

    @Test
    fun searchStarHintOpensActionsForTheSelectedResultInNormalMode() {
        home.awaitFile("one.txt")
        search.openFromHint()

        search.enterQuery("note")
        search.clickResultsHint()
        home.awaitFile("note.md")
        search.assertNormalModeActionsAvailable()

        search.openActionsForSelectedResultUsingHint()
        search.assertActionOptionsIncludeRenameAndDetails()
    }

    @Test
    fun backFromSearchActionsRestoresFocusToTheResultRow() {
        home.awaitFile("one.txt")
        search.openFromHint()

        search.enterQuery("note")
        search.clickResultsHint()
        home.awaitFile("note.md")
        search.openActionsForSelectedResultUsingHint()

        back()
        home.awaitFile("note.md")
        search.assertResultFocusRestored()
    }

    @Test
    fun searchBackHintErasesBeforeItCloses() {
        home.awaitFile("one.txt")
        search.openFromHint()

        search.enterQuery("note")
        search.clickBackHint()
        search.assertQueryContains("not")
        search.clickBackHint()
        search.assertQueryContains("no")
    }

    @Test
    fun editNameDownHintFocusesSaveAndOkSaves() {
        home.awaitFile("one.txt")
        home.focusFiles()
        home.pressGridKey(Key.DirectionRight)
        home.awaitFile("Documents")
        home.clickFile("Documents")
        home.awaitFile("note.md")
        home.focusFiles()
        actions.openWithStar()
        actions.focusList()
        actions.chooseNewFolder()
        editName.awaitField()

        editName.typeName("HintFolder")
        editName.clickDownHint()
        editName.assertSaveFocused()
        editName.clickOkHint()
        home.awaitFile("note.md")
        assertTrue(fixture.file("Documents/sub/HintFolder").isDirectory)
    }

    @Test
    fun callHintOpensTheSelectedFile() {
        registerViewHandler()
        home.awaitFile("one.txt")
        home.clickHint("Call")
        hardware.awaitActivityStarted()
        val chooser = shadowOf(activity).nextStartedActivity
        assertNotNull(chooser)
        assertEquals(android.content.Intent.ACTION_CHOOSER, chooser!!.action)
    }
}
