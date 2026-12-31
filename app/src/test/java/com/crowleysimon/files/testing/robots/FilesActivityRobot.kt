package com.crowleysimon.files.testing.robots

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.crowleysimon.files.MainActivity
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast

/** Thin Layer-4 driver owning [MainActivity] and its per-screen robots. */
class FilesActivityRobot : TestRule {
    val composeRule = createAndroidComposeRule<MainActivity>()

    val activity: MainActivity get() = composeRule.activity

    val home = FilesHomeRobot(this)
    val actions = ActionsRobot(this)
    val search = SearchRobot(this)
    val editName = EditNameRobot(this)
    val destination = DestinationRobot(this)
    val settings = SettingsRobot(this)

    override fun apply(base: Statement, description: Description): Statement =
        composeRule.apply(base, description)

    fun waitForIdle() = composeRule.waitForIdle()

    fun waitUntil(timeoutMillis: Long = 5_000, condition: () -> Boolean) =
        composeRule.waitUntil(timeoutMillis, condition)

    fun <T> runOnUiThread(action: () -> T): T = composeRule.runOnUiThread(action)

    fun recreateActivity() {
        composeRule.activityRule.scenario.recreate()
        waitForIdle()
    }

    fun back() {
        runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        waitForIdle()
    }

    /** Exact native hardware dispatch, including repeat code and same-time DOWN/UP events. */
    fun dispatchHardware(keyCode: Int, repeat: Int = 0) {
        runOnUiThread {
            val now = SystemClock.uptimeMillis()
            activity.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, repeat))
            activity.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, repeat))
        }
        waitForIdle()
    }

    /**
     * Dispatches DOWN(0), DOWN(1), ..., DOWN(repeats), UP(repeats), one event per
     * frame with no UP between repeats, preserving event timestamps.
     */
    fun holdKey(keyCode: Int, repeats: Int) {
        val downTime = SystemClock.uptimeMillis()
        for (repeat in 0..repeats) {
            runOnUiThread {
                val now = downTime + repeat * 50L
                activity.dispatchKeyEvent(KeyEvent(downTime, now, KeyEvent.ACTION_DOWN, keyCode, repeat))
            }
            waitForIdle()
        }
        runOnUiThread {
            val now = downTime + (repeats + 1) * 50L
            activity.dispatchKeyEvent(KeyEvent(downTime, now, KeyEvent.ACTION_UP, keyCode, repeats))
        }
        waitForIdle()
    }

    /** Pre-IME ViewRoot dispatch path required before T9's printable-key filter. */
    fun dispatchBeforeIme(keyCode: Int, action: Int = KeyEvent.ACTION_DOWN): Boolean {
        val view = (composeRule.onRoot().fetchSemanticsNode().root as ViewRootForTest).view
        runOnUiThread { view.requestFocus() }
        waitForIdle()
        var consumed = false
        runOnUiThread { consumed = view.dispatchKeyEventPreIme(KeyEvent(action, keyCode)) }
        waitForIdle()
        return consumed
    }

    fun awaitActivityStarted() {
        waitUntil(5_000) { shadowOf(activity).peekNextStartedActivity() != null }
    }

    fun awaitFileOpenResult() {
        waitUntil(5_000) {
            ShadowToast.getTextOfLatestToast() != null ||
                shadowOf(activity).peekNextStartedActivity() != null
        }
    }

    fun awaitHintBar() = awaitTag(HINT_BAR)

    fun assertHintBarAbsent() = assertTagAbsent(HINT_BAR)

    internal fun awaitText(text: String) =
        composeRule.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 5_000)

    internal fun awaitTextGone(text: String) =
        composeRule.waitUntilDoesNotExist(hasText(text), timeoutMillis = 5_000)

    internal fun awaitTextContaining(text: String) {
        waitUntil(5_000) {
            runCatching { composeRule.onNodeWithText(text, substring = true).assertExists() }.isSuccess
        }
    }

    internal fun awaitTextContainingGone(text: String) {
        waitUntil(5_000) {
            runCatching { composeRule.onNodeWithText(text, substring = true).assertDoesNotExist() }.isSuccess
        }
    }

    internal fun awaitTag(tag: String) =
        composeRule.waitUntilExactlyOneExists(hasTestTag(tag), timeoutMillis = 5_000)

    internal fun assertTextDisplayed(text: String, substring: Boolean = false) {
        composeRule.onNodeWithText(text, substring = substring).assertIsDisplayed()
    }

    internal fun assertTextExists(text: String, substring: Boolean = false) {
        composeRule.onNodeWithText(text, substring = substring).assertExists()
    }

    internal fun assertTextAbsent(text: String, substring: Boolean = false) {
        composeRule.onNodeWithText(text, substring = substring).assertDoesNotExist()
    }

    internal fun assertTextSelected(text: String) {
        composeRule.onNodeWithText(text).assertIsSelected()
    }

    internal fun assertTagExists(tag: String) {
        composeRule.onNodeWithTag(tag).assertExists()
    }

    internal fun assertTagAbsent(tag: String) {
        composeRule.onNodeWithTag(tag).assertDoesNotExist()
    }

    internal fun assertTagFocused(tag: String) {
        composeRule.onNodeWithTag(tag).assertIsFocused()
    }

    internal fun assertTagNotFocused(tag: String) {
        composeRule.onNodeWithTag(tag).assertIsNotFocused()
    }

    internal fun assertTagTextContains(tag: String, text: String, substring: Boolean = false) {
        composeRule.onNodeWithTag(tag).assertTextContains(text, substring = substring)
    }

    internal fun clickTag(tag: String) {
        composeRule.onNodeWithTag(tag).performClick()
    }

    internal fun clickText(text: String, substring: Boolean = false) {
        composeRule.onNodeWithText(text, substring = substring).performClick()
    }

    internal fun focusTag(tag: String) {
        composeRule.onNodeWithTag(tag).requestFocus()
    }

    internal fun pressKey(key: Key, tag: String) {
        composeRule.onNodeWithTag(tag).performKeyInput { pressKey(key) }
    }

    internal fun typeText(tag: String, text: String) {
        composeRule.onNodeWithTag(tag).performTextInput(text)
    }

    internal fun replaceText(tag: String, text: String) {
        composeRule.onNodeWithTag(tag).performTextReplacement(text)
    }

    internal fun performImeAction(tag: String) {
        composeRule.onNodeWithTag(tag).performImeAction()
    }

    internal fun editableText(tag: String): String =
        composeRule.onNodeWithTag(tag)
            .fetchSemanticsNode()
            .config[SemanticsProperties.EditableText]
            .text

    internal fun textTop(text: String): Float =
        composeRule.onNodeWithText(text).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top

    internal fun numberKey(position: Int): Key = when (position) {
        1 -> Key.One
        2 -> Key.Two
        3 -> Key.Three
        4 -> Key.Four
        5 -> Key.Five
        6 -> Key.Six
        7 -> Key.Seven
        8 -> Key.Eight
        9 -> Key.Nine
        else -> error("Unsupported keypad position $position")
    }

    private companion object {
        const val HINT_BAR = "hint-bar"
    }
}
