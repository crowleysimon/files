package com.crowleysimon.files.testing.robots.pickers

import android.content.Intent
import android.os.Looper
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.crowleysimon.files.MainActivity
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.Shadows.shadowOf

/** Owns the intent-driven ActivityScenarioRule and AndroidComposeTestRule for document pickers. */
abstract class PickerActivityRobot(intent: Intent) : TestRule {
    protected val composeRule = AndroidComposeTestRule(ActivityScenarioRule<MainActivity>(intent)) { rule ->
        lateinit var activity: MainActivity
        rule.scenario.onActivity { activity = it }
        activity
    }

    private var resultActivity: MainActivity? = null

    val activityResultCode: Int
        get() = shadowOf(requireResultActivity()).resultCode

    val activityResultIntent: Intent?
        get() = shadowOf(requireResultActivity()).resultIntent

    val activityPackageName: String
        get() = requireResultActivity().packageName

    val activityIsFinishing: Boolean
        get() = requireResultActivity().isFinishing

    override fun apply(base: Statement, description: Description): Statement =
        composeRule.apply(base, description)

    protected fun observeResultActivity(): MainActivity =
        composeRule.activity.also { resultActivity = it }

    /** Do not add an idle wait here: delivery explicitly pumps the main looper below. */
    protected fun dispatchBack() {
        val owner = observeResultActivity()
        composeRule.runOnUiThread { owner.onBackPressedDispatcher.onBackPressed() }
        awaitFinished(owner)
    }

    protected fun awaitResultDelivery() = awaitFinished(requireResultActivity())

    protected fun searchForText(query: String) {
        clickTag("hint-#")
        awaitTag("search-field")
        composeRule.onNodeWithTag("search-field").performTextInput(query)
        clickTag("hint-▼")
    }

    protected fun clickStarHint() = clickTag("hint-✱")

    protected fun awaitText(text: String) =
        composeRule.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 5_000)

    protected fun awaitTag(tag: String) =
        composeRule.waitUntilExactlyOneExists(hasTestTag(tag), timeoutMillis = 5_000)

    protected fun assertTextSelected(text: String) {
        composeRule.onNodeWithText(text).assertIsSelected()
    }

    protected fun assertTextExists(text: String) {
        composeRule.onNodeWithText(text).assertExists()
    }

    protected fun assertTextAbsent(text: String) {
        composeRule.onNodeWithText(text).assertDoesNotExist()
    }

    protected fun assertTagAbsent(tag: String) {
        composeRule.onNodeWithTag(tag).assertDoesNotExist()
    }

    protected fun clickTag(tag: String) {
        composeRule.onNodeWithTag(tag).performClick()
    }

    protected fun clickText(text: String) {
        composeRule.onNodeWithText(text).performClick()
    }

    protected fun focusTag(tag: String) {
        composeRule.onNodeWithTag(tag).requestFocus()
        composeRule.waitForIdle()
    }

    protected fun pressKey(key: Key, tag: String) {
        composeRule.onNodeWithTag(tag).performKeyInput { pressKey(key) }
    }

    /** A picker delivery hops through a ViewModel coroutine and needs the main looper drained. */
    private fun awaitFinished(owner: MainActivity) {
        composeRule.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            owner.isFinishing
        }
    }

    private fun requireResultActivity(): MainActivity =
        requireNotNull(resultActivity) { "No picker result has been requested" }
}
