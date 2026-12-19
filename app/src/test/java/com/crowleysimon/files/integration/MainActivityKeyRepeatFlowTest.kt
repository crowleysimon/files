package com.crowleysimon.files.integration

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.robolectric.Shadows.shadowOf

@HiltAndroidTest
class MainActivityKeyRepeatFlowTest : IntegrationTestBase() {
    @Test
    fun repeatedDirectionPressesMoveMoreThanOneRow() {
        waitForText("one.txt")
        focusHome()

        pressHome(Key.DirectionDown)
        pressHome(Key.DirectionDown)

        composeRule.onNodeWithText("photo.jpg").assertIsSelected()
    }

    @Test
    fun heldCallOpensAtMostOneChooser() {
        registerViewHandler()
        waitForText("one.txt")
        focusHome()

        dispatchHardware(android.view.KeyEvent.KEYCODE_CALL, repeat = 0)
        composeRule.waitUntil(5_000) { shadowOf(composeRule.activity).peekNextStartedActivity() != null }
        assertEquals(
            android.content.Intent.ACTION_CHOOSER,
            shadowOf(composeRule.activity).nextStartedActivity?.action,
        )

        dispatchHardware(android.view.KeyEvent.KEYCODE_CALL, repeat = 1)
        assertNull(shadowOf(composeRule.activity).peekNextStartedActivity())
    }
}
