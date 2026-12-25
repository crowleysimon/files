package com.crowleysimon.files.testing.robots

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
import androidx.compose.ui.unit.DpRect
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.crowleysimon.files.MainActivity
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/** Owns a Compose rule; domain robots use Find-related screen operations. */
open class ComposeRobot<R : ComposeTestRule>(
    protected val composeRule: R,
) : TestRule, ScreenInteractions {
    final override fun apply(base: Statement, description: Description): Statement = composeRule.apply(base, description)

    fun setContent(content: @Composable () -> Unit) {
        check(composeRule is ComposeContentTestRule) { "Content requires a content-capable rule" }
        composeRule.setContent(content)
    }

    override fun waitForIdle() = composeRule.waitForIdle()
    override fun waitUntil(timeoutMillis: Long, condition: () -> Boolean) =
        composeRule.waitUntil(timeoutMillis, condition)
    override fun <T> runOnIdle(action: () -> T): T = composeRule.runOnIdle(action)
    override fun <T> runOnUiThread(action: () -> T): T = composeRule.runOnUiThread(action)
    override fun awaitText(text: String) =
        composeRule.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 5_000)
    override fun awaitTextGone(text: String) =
        composeRule.waitUntilDoesNotExist(hasText(text), timeoutMillis = 5_000)
    override fun awaitTag(tag: String) =
        composeRule.waitUntilExactlyOneExists(hasTestTag(tag), timeoutMillis = 5_000)
    override fun assertTagDisplayed(tag: String) { composeRule.onNodeWithTag(tag).assertIsDisplayed() }
    override fun assertTagExists(tag: String) { composeRule.onNodeWithTag(tag).assertExists() }
    override fun assertTagAbsent(tag: String) { composeRule.onNodeWithTag(tag).assertDoesNotExist() }
    override fun assertTagFocused(tag: String) { composeRule.onNodeWithTag(tag).assertIsFocused() }
    override fun assertTagNotFocused(tag: String) { composeRule.onNodeWithTag(tag).assertIsNotFocused() }
    override fun assertTagNotFocusable(tag: String) {
        composeRule.onNodeWithTag(tag).assert(androidx.compose.ui.test.isNotFocusable())
    }
    override fun assertTagHasClickAction(tag: String) {
        composeRule.onNodeWithTag(tag).assertHasClickAction()
    }
    override fun assertTextDisplayed(text: String, substring: Boolean) {
        composeRule.onNodeWithText(text, substring = substring).assertIsDisplayed()
    }
    override fun assertTextExists(text: String, substring: Boolean) {
        composeRule.onNodeWithText(text, substring = substring).assertExists()
    }
    override fun assertTextAbsent(text: String, substring: Boolean) {
        composeRule.onNodeWithText(text, substring = substring).assertDoesNotExist()
    }
    override fun assertTagTextContains(tag: String, text: String, substring: Boolean) {
        composeRule.onNodeWithTag(tag).assertTextContains(text, substring = substring)
    }
    override fun assertTagSelected(tag: String) { composeRule.onNodeWithTag(tag).assertIsSelected() }
    override fun assertTextSelected(text: String) { composeRule.onNodeWithText(text).assertIsSelected() }
    override fun clickTag(tag: String) { composeRule.onNodeWithTag(tag).performClick() }
    override fun clickText(text: String, substring: Boolean) {
        composeRule.onNodeWithText(text, substring = substring).performClick()
    }
    override fun focusTag(tag: String) { composeRule.onNodeWithTag(tag).requestFocus() }
    override fun pressKey(key: Key, tag: String) {
        val node = if (tag == ROOT) composeRule.onRoot() else composeRule.onNodeWithTag(tag)
        node.performKeyInput { pressKey(key) }
    }
    override fun replaceText(tag: String, text: String) { composeRule.onNodeWithTag(tag).performTextReplacement(text) }
    override fun typeText(tag: String, text: String) { composeRule.onNodeWithTag(tag).performTextInput(text) }
    override fun submitText(tag: String) { composeRule.onNodeWithTag(tag).performImeAction() }
    override fun rootBounds(): DpRect = composeRule.onRoot().getUnclippedBoundsInRoot()
    override fun tagBounds(tag: String): DpRect = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
    override fun boundsInRootOfText(text: String): Rect =
        composeRule.onNodeWithText(text).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    override fun verticalScrollValue(tag: String): Float =
        composeRule.onNodeWithTag(tag).fetchSemanticsNode().config[
            androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange
        ].value()

    override fun assertEnabledHintChips() {
        val hints = mutableListOf<androidx.compose.ui.semantics.SemanticsNode>()
        fun collectEnabled(node: androidx.compose.ui.semantics.SemanticsNode) {
            val tag = if (node.config.contains(androidx.compose.ui.semantics.SemanticsProperties.TestTag)) {
                node.config[androidx.compose.ui.semantics.SemanticsProperties.TestTag]
            } else null
            if (tag != null && tag.startsWith("hint-") && tag != "hint-bar") {
                hints += node
            }
            node.children.forEach(::collectEnabled)
        }
        collectEnabled(composeRule.onNodeWithTag("hint-bar").fetchSemanticsNode())
        org.junit.Assert.assertTrue("expected at least the New folder hint", hints.isNotEmpty())
        hints.forEach { node ->
            val tag = node.config[androidx.compose.ui.semantics.SemanticsProperties.TestTag]
            org.junit.Assert.assertTrue(
                "hint $tag is inert",
                node.config.contains(androidx.compose.ui.semantics.SemanticsActions.OnClick) &&
                    !node.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled),
            )
        }
    }
    override fun boundsInRoot(tag: String, displayed: Boolean): Rect =
        composeRule.onNodeWithTag(tag).let { if (displayed) it.assertIsDisplayed() else it }.fetchSemanticsNode().boundsInRoot

    protected companion object { const val ROOT = "<root>" }
}

/** Original isolated-composition owner. */
class ScreenTestHarness : ComposeRobot<ComposeContentTestRule>(createComposeRule())

/** Original v2 isolated ComponentActivity owner for focus and host lifecycle. */
class ComponentActivityHarness : ComposeRobot<
    androidx.compose.ui.test.junit4.AndroidComposeTestRule<ActivityScenarioRule<androidx.activity.ComponentActivity>, androidx.activity.ComponentActivity>
>(createAndroidComposeRule<androidx.activity.ComponentActivity>()) {
    val activity: androidx.activity.ComponentActivity get() = composeRule.activity

    fun back() {
        runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        waitForIdle()
    }
}

/** Original Files main-activity owner, unless a test declares a picker-specific rule itself. */
class FilesActivityRobot : ComposeRobot<
    androidx.compose.ui.test.junit4.AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
>(createAndroidComposeRule<MainActivity>()) {
    val activity: MainActivity get() = composeRule.activity

    fun recreateActivity() = composeRule.activityRule.scenario.recreate()

    /** Exact native hardware dispatch, including repeat code and same-time DOWN/UP events. */
    fun dispatchHardware(keyCode: Int, repeat: Int = 0) {
        runOnUiThread {
            val now = android.os.SystemClock.uptimeMillis()
            activity.dispatchKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_DOWN, keyCode, repeat))
            activity.dispatchKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_UP, keyCode, repeat))
        }
        waitForIdle()
    }

    /** Pre-IME path required by existing tests; it must not become performKeyInput. */
    fun dispatchBeforeIme(keyCode: Int, action: Int = android.view.KeyEvent.ACTION_DOWN): Boolean {
        val view = (composeRule.onRoot().fetchSemanticsNode().root as androidx.compose.ui.platform.ViewRootForTest).view
        runOnUiThread { view.requestFocus() }
        waitForIdle()
        var consumed = false
        runOnUiThread { consumed = view.dispatchKeyEventPreIme(android.view.KeyEvent(action, keyCode)) }
        waitForIdle()
        return consumed
    }

    fun editableText(tag: String): String =
        composeRule.onNodeWithTag(tag)
            .fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.EditableText]
            .text

    fun back() {
        runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        waitForIdle()
    }
}

/** Explicit forwarders keep named/default arguments available on each screen robot. */
abstract class ScreenRobot<I : ScreenInteractions>(protected val driver: I) {
    fun waitForIdle() = driver.waitForIdle()
    fun waitUntil(timeoutMillis: Long = 5_000, condition: () -> Boolean) = driver.waitUntil(timeoutMillis, condition)
    fun <T> runOnIdle(action: () -> T): T = driver.runOnIdle(action)
    fun <T> runOnUiThread(action: () -> T): T = driver.runOnUiThread(action)
    fun awaitText(text: String) = driver.awaitText(text)
    fun awaitTextGone(text: String) = driver.awaitTextGone(text)
    fun awaitTag(tag: String) = driver.awaitTag(tag)
    fun assertTagDisplayed(tag: String) = driver.assertTagDisplayed(tag)
    fun assertTagExists(tag: String) = driver.assertTagExists(tag)
    fun assertTagAbsent(tag: String) = driver.assertTagAbsent(tag)
    fun assertTagFocused(tag: String) = driver.assertTagFocused(tag)
    fun assertTagNotFocused(tag: String) = driver.assertTagNotFocused(tag)
    fun assertTagNotFocusable(tag: String) = driver.assertTagNotFocusable(tag)
    fun assertTagHasClickAction(tag: String) = driver.assertTagHasClickAction(tag)
    fun assertTextDisplayed(text: String, substring: Boolean = false) = driver.assertTextDisplayed(text, substring)
    fun assertTextExists(text: String, substring: Boolean = false) = driver.assertTextExists(text, substring)
    fun assertTextAbsent(text: String, substring: Boolean = false) = driver.assertTextAbsent(text, substring)
    fun assertTagTextContains(tag: String, text: String, substring: Boolean = false) = driver.assertTagTextContains(tag, text, substring)
    fun assertTagSelected(tag: String) = driver.assertTagSelected(tag)
    fun assertTextSelected(text: String) = driver.assertTextSelected(text)
    fun clickTag(tag: String) = driver.clickTag(tag)
    fun clickText(text: String, substring: Boolean = false) = driver.clickText(text, substring)
    fun focusTag(tag: String) = driver.focusTag(tag)
    fun pressKey(key: Key, tag: String) = driver.pressKey(key, tag)
    fun replaceText(tag: String, text: String) = driver.replaceText(tag, text)
    fun typeText(tag: String, text: String) = driver.typeText(tag, text)
    fun submitText(tag: String) = driver.submitText(tag)
    fun rootBounds() = driver.rootBounds()
    fun tagBounds(tag: String) = driver.tagBounds(tag)
    fun boundsInRoot(tag: String, displayed: Boolean = false) = driver.boundsInRoot(tag, displayed)
    fun boundsInRootOfText(text: String) = driver.boundsInRootOfText(text)
    fun verticalScrollValue(tag: String) = driver.verticalScrollValue(tag)
    fun assertEnabledHintChips() = driver.assertEnabledHintChips()
}
