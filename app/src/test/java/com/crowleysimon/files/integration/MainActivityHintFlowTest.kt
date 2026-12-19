package com.crowleysimon.files.integration

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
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
        waitForText("one.txt")

        focusHome()
        pressHome(androidx.compose.ui.input.key.Key.DirectionRight)
        waitForText("Documents")
        composeRule.onNodeWithTag("hint-#").performClick()
        waitForTag("search-field")

        composeRule.onNodeWithTag("search-field").performTextInput("note")
        composeRule.onNodeWithTag("hint-▼").performClick()
        waitForText("note.md")
        back()
        waitForText("Documents")
        back()
        waitForText("one.txt")
    }

    @Test
    fun searchStarHintOpensActionsForTheSelectedResultInNormalMode() {
        waitForText("one.txt")
        composeRule.onNodeWithTag("hint-#").performClick()
        waitForTag("search-field")

        composeRule.onNodeWithTag("search-field").performTextInput("note")
        composeRule.onNodeWithTag("hint-▼").performClick()
        waitForText("note.md")
        composeRule.onNodeWithText("Actions").assertExists()
        composeRule.onNodeWithText("Details").assertDoesNotExist()

        composeRule.onNodeWithTag("hint-✱").performClick()
        waitForTag("actions-list")
        composeRule.onNodeWithText("Rename", substring = true).assertExists()
        composeRule.onNodeWithText("Details", substring = true).assertExists()
    }

    @Test
    fun backFromSearchActionsRestoresFocusToTheResultRow() {
        waitForText("one.txt")
        composeRule.onNodeWithTag("hint-#").performClick()
        waitForTag("search-field")

        composeRule.onNodeWithTag("search-field").performTextInput("note")
        composeRule.onNodeWithTag("hint-▼").performClick()
        waitForText("note.md")
        composeRule.onNodeWithTag("hint-✱").performClick()
        waitForTag("actions-list")

        back()
        waitForText("note.md")
        composeRule.onNodeWithText("note.md").assertIsSelected()
        composeRule.onNodeWithTag("search-results").assertIsFocused()
        composeRule.onNodeWithTag("search-field").assertIsNotFocused()
        composeRule.onNodeWithTag("hint-✱").assertExists()
        composeRule.onNodeWithText("Actions").assertExists()
        composeRule.onNodeWithTag("hint-OK").assertDoesNotExist()
    }

    @Test
    fun searchBackHintErasesBeforeItCloses() {
        waitForText("one.txt")
        composeRule.onNodeWithTag("hint-#").performClick()
        waitForTag("search-field")

        composeRule.onNodeWithTag("search-field").performTextInput("note")
        composeRule.onNodeWithTag("hint-Back").performClick()
        composeRule.onNodeWithTag("search-field").assertTextContains("not")
        composeRule.onNodeWithTag("hint-Back").performClick()
        composeRule.onNodeWithTag("search-field").assertTextContains("no")
    }

    @Test
    fun editNameDownHintFocusesSaveAndOkSaves() {
        waitForText("one.txt")
        focusHome()
        pressHome(androidx.compose.ui.input.key.Key.DirectionRight)
        waitForText("Documents")
        composeRule.onNodeWithText("Documents").performClick()
        waitForText("note.md")
        focusHome()
        dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        waitForText("Actions")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.onNodeWithTag("actions-list").performKeyInput {
            pressKey(androidx.compose.ui.input.key.Key.Seven)
        }
        waitForTag("edit-name-field")

        composeRule.onNodeWithTag("edit-name-field").performTextInput("HintFolder")
        composeRule.onNodeWithTag("hint-▼").performClick()
        composeRule.onNodeWithTag("edit-name-save").assertIsFocused()
        composeRule.onNodeWithTag("hint-OK").performClick()
        waitForText("note.md")
        assertTrue(fixture.file("Documents/sub/HintFolder").isDirectory)
    }

    @Test
    fun callHintOpensTheSelectedFile() {
        registerViewHandler()
        waitForText("one.txt")
        composeRule.onNodeWithTag("hint-Call").performClick()
        composeRule.waitUntil(5_000) { shadowOf(composeRule.activity).peekNextStartedActivity() != null }
        val chooser = shadowOf(composeRule.activity).nextStartedActivity
        assertNotNull(chooser)
        assertEquals(android.content.Intent.ACTION_CHOOSER, chooser!!.action)
    }
}
