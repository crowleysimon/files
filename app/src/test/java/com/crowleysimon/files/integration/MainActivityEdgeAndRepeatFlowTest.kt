package com.crowleysimon.files.integration

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf

@HiltAndroidTest
class MainActivityEdgeAndRepeatFlowTest : IntegrationTestBase() {

    @Test
    fun renameValidationErrorsBlockSaveUntilCorrected() {
        waitForText("one.txt")
        openDocuments()

        // Focus note.md (item 2) -> * -> Rename (3).
        focusHome()
        pressHome(Key.DirectionDown)
        composeRule.onNodeWithText("note.md").assertIsSelected()
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Three) }
        waitForTag("edit-name-field")

        // Unchanged name is rejected.
        composeRule.onNodeWithTag("edit-name-field").performKeyInput { pressKey(Key.DirectionCenter) }
        waitForText("That is already the name.")

        // Path separator is rejected.
        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("bad/name.md")
        composeRule.onNodeWithTag("edit-name-field").performKeyInput { pressKey(Key.DirectionCenter) }
        waitForText("A name cannot contain / or \\")

        // Existing sibling name is rejected by real filesystem check.
        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("report.txt")
        composeRule.onNodeWithTag("edit-name-field").performKeyInput { pressKey(Key.DirectionCenter) }
        waitForText("A file or folder with that name already exists")
        assertTrue(fixture.note.isFile)
        assertTrue(fixture.report.isFile)

        // Valid name succeeds and persists to disk.
        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("fixed.md")
        composeRule.onNodeWithTag("edit-name-field").performKeyInput { pressKey(Key.DirectionCenter) }
        waitForText("fixed.md")
        assertFalse(fixture.note.exists())
        assertTrue(fixture.file("Documents/fixed.md").isFile)
    }

    @Test
    fun shareActionLaunchesSendChooserWithFileProviderUri() {
        registerSendHandler()
        waitForText("one.txt")
        focusHome()

        // Recent tab focuses one.txt -> * -> Share (2).
        dispatchHardware(KeyEvent.KEYCODE_STAR)
        waitForTag("actions-list")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Two) }

        composeRule.waitUntil(5_000) {
            shadowOf(composeRule.activity).peekNextStartedActivity() != null
        }

        val chooser = nextStartedIntent()
        assertNotNull(chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser!!.action)
        val sendIntent = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(sendIntent)
        assertEquals(Intent.ACTION_SEND, sendIntent!!.action)
        val streamUri = sendIntent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        assertNotNull(streamUri)
        assertEquals("content", streamUri!!.scheme)
        assertEquals("${composeRule.activity.packageName}.fileprovider", streamUri.authority)
        assertTrue((sendIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)

        // Actions popped back to Home after launching share.
        waitForText("one.txt")
        composeRule.onNodeWithTag("actions-list").assertDoesNotExist()
    }

    @Test
    fun heldHardwareKeyStreamsCollapseToSingleAction() {
        registerViewHandler()
        waitForText("one.txt")
        focusHome()

        // Held * stream: DOWN(0), DOWN(1), DOWN(2), DOWN(3), UP(3) pushes Actions only once.
        holdHardwareKey(KeyEvent.KEYCODE_STAR, repeats = 3)
        waitForTag("actions-list")
        back()
        waitForText("one.txt")
        composeRule.onNodeWithTag("actions-list").assertDoesNotExist()

        // Held # stream pushes Search only once.
        focusHome()
        holdHardwareKey(KeyEvent.KEYCODE_POUND, repeats = 3)
        waitForTag("search-field")
        back()
        waitForText("one.txt")
        composeRule.onNodeWithTag("search-field").assertDoesNotExist()

        // Held Call stream starts at most one chooser.
        focusHome()
        holdHardwareKey(KeyEvent.KEYCODE_CALL, repeats = 3)
        composeRule.waitUntil(5_000) {
            shadowOf(composeRule.activity).peekNextStartedActivity() != null
        }
        assertEquals(Intent.ACTION_CHOOSER, nextStartedIntent()?.action)
        assertNull(shadowOf(composeRule.activity).peekNextStartedActivity())
    }

    /**
     * Dispatches a real hardware key hold stream: DOWN(0), DOWN(1), ..., DOWN(repeats), UP(repeats),
     * one event per frame with no UP between repeats.
     */
    private fun holdHardwareKey(keyCode: Int, repeats: Int) {
        val downTime = SystemClock.uptimeMillis()
        for (repeat in 0..repeats) {
            composeRule.runOnUiThread {
                val now = downTime + repeat * 50L
                composeRule.activity.dispatchKeyEvent(
                    KeyEvent(downTime, now, KeyEvent.ACTION_DOWN, keyCode, repeat),
                )
            }
            composeRule.waitForIdle()
        }
        composeRule.runOnUiThread {
            val now = downTime + (repeats + 1) * 50L
            composeRule.activity.dispatchKeyEvent(
                KeyEvent(downTime, now, KeyEvent.ACTION_UP, keyCode, repeats),
            )
        }
        composeRule.waitForIdle()
    }

    private fun registerSendHandler() {
        val component = ComponentName("com.example.sharer", "com.example.sharer.ShareActivity")
        val pm = shadowOf(composeRule.activity.packageManager)
        pm.addActivityIfNotPresent(component)
        val filter = IntentFilter(Intent.ACTION_SEND).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addDataType("*/*")
        }
        pm.addIntentFilterForActivity(component, filter)
    }

    private fun openDocuments() {
        focusHome()
        pressHome(Key.DirectionRight)
        waitForText("Documents")
        pressHome(Key.Two)
        pressHome(Key.DirectionCenter)
        waitForText("note.md")
    }
}
