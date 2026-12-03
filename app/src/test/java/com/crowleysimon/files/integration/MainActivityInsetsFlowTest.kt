package com.crowleysimon.files.integration

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Test

@HiltAndroidTest
class MainActivityInsetsFlowTest : IntegrationTestBase() {
    @Test
    fun hintBarStaysPinnedAcrossHomeActionsDetailsSearchStorageAndSettings() {
        waitForText("one.txt")
        assertPinned()

        focusHome()
        dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        waitForText("Actions")
        assertHidden()
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Eight) }
        waitForText("Details")
        assertHidden()
        back()
        waitForText("Actions")
        back()
        waitForText("one.txt")

        composeRule.onNodeWithTag("hint-#").performClick()
        waitForTag("search-field")
        assertPinned()
        back()
        waitForText("one.txt")

        focusHome()
        pressHome(Key.DirectionRight)
        waitForText("Documents")
        pressHome(Key.DirectionDown)
        pressHome(Key.DirectionDown)
        dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        waitForText("Actions")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Four) }
        waitForText("Storage")
        assertHidden()
        back()
        waitForText("Actions")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Five) }
        waitForText("Settings")
        assertPinned()
    }

    private fun assertPinned() {
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        val bar = composeRule.onNodeWithTag("hint-bar").getUnclippedBoundsInRoot()
        assertEquals(root.bottom.value, bar.bottom.value, 1f)
    }

    private fun assertHidden() {
        composeRule.onNodeWithTag("hint-bar").assertDoesNotExist()
    }
}
