package com.crowleysimon.files.integration

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Test

@HiltAndroidTest
class MainActivityStateFlowTest : IntegrationTestBase() {
    @Test
    fun focusedRecentRowSurvivesATabRoundTrip() {
        waitForText("one.txt")
        composeRule.onNodeWithText("one.txt").assertIsSelected()
        focusHome()

        pressHome(Key.DirectionRight)
        waitForText("Documents")
        pressHome(Key.DirectionLeft)
        waitForText("one.txt")

        composeRule.onNodeWithText("one.txt").assertIsSelected()
    }

    @Test
    fun focusedRecentRowSurvivesAPushedScreen() {
        waitForText("one.txt")
        composeRule.onNodeWithText("one.txt").assertIsSelected()
        focusHome()
        dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        waitForText("Actions")

        back()
        waitForText("one.txt")
        composeRule.onNodeWithText("one.txt").assertIsSelected()
    }

    @Test
    fun activityRecreationKeepsTheFolderAndItsFocus() {
        waitForText("one.txt")
        focusHome()
        pressHome(Key.DirectionRight)
        waitForText("Documents")
        pressHome(Key.Two)
        pressHome(Key.DirectionCenter)
        waitForText("note.md")
        pressHome(Key.DirectionDown)
        composeRule.onNodeWithText("note.md").assertIsSelected()

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()

        waitForText("note.md")
        composeRule.onNodeWithText("note.md").assertIsSelected()
    }
}
